package com.orderengine.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderengine.contracts.events.AuthorizePaymentCommand;
import com.orderengine.contracts.events.EventEnvelope;
import com.orderengine.contracts.events.KafkaTopics;
import com.orderengine.contracts.events.PaymentAuthorizedEvent;
import com.orderengine.contracts.events.PaymentFailedEvent;
import com.orderengine.payment.model.Payment;
import com.orderengine.payment.model.PaymentOutboxEvent;
import com.orderengine.payment.model.PaymentProcessedEvent;
import com.orderengine.payment.repository.PaymentOutboxRepository;
import com.orderengine.payment.repository.PaymentProcessedEventRepository;
import com.orderengine.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentSagaService {

    private static final Logger log = LoggerFactory.getLogger(PaymentSagaService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentProcessedEventRepository processedEventRepository;
    private final PaymentOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public PaymentSagaService(
            PaymentRepository paymentRepository,
            PaymentProcessedEventRepository processedEventRepository,
            PaymentOutboxRepository outboxRepository,
            ObjectMapper objectMapper) {
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void handleAuthorizePayment(UUID eventId, String traceId, AuthorizePaymentCommand command) {
        if (processedEventRepository.existsById(eventId)) {
            log.info("Duplicate AuthorizePaymentCommand ignored [eventId={}]", eventId);
            return;
        }
        processedEventRepository.save(new PaymentProcessedEvent(eventId, "AuthorizePaymentCommand"));

        // Idempotent guard per orderId
        if (paymentRepository.findByOrderId(command.getOrderId()).isPresent()) {
            log.info("Payment already processed for orderId={}", command.getOrderId());
            return;
        }

        String paymentId = "pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        boolean shouldDecline = "pm_tok_decline".equalsIgnoreCase(command.getPaymentMethodToken())
                || command.getAmountCents() > 1_000_000L;

        if (shouldDecline) {
            String reason = "CARD_DECLINED";
            Payment failed = new Payment(
                    paymentId,
                    command.getOrderId(),
                    command.getCustomerId(),
                    command.getAmountCents(),
                    command.getCurrency(),
                    "FAILED",
                    null,
                    reason
            );
            paymentRepository.save(failed);

            enqueueOutbox(command.getOrderId().toString(), "PaymentFailedEvent", traceId,
                    new PaymentFailedEvent(command.getOrderId(), reason));

            log.warn("Payment declined [orderId={}, paymentId={}, reason={}]",
                    command.getOrderId(), paymentId, reason);
            return;
        }

        String providerRef = "psp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        Instant authorizedAt = Instant.now();

        Payment authorized = new Payment(
                paymentId,
                command.getOrderId(),
                command.getCustomerId(),
                command.getAmountCents(),
                command.getCurrency(),
                "AUTHORIZED",
                providerRef,
                null
        );
        paymentRepository.save(authorized);

        enqueueOutbox(command.getOrderId().toString(), "PaymentAuthorizedEvent", traceId,
                new PaymentAuthorizedEvent(command.getOrderId(), paymentId, providerRef, authorizedAt));

        log.info("Payment authorized [orderId={}, paymentId={}, providerRef={}]",
                command.getOrderId(), paymentId, providerRef);
    }

    private <T> void enqueueOutbox(String aggregateId, String eventType, String traceId, T payload) {
        EventEnvelope<T> envelope = EventEnvelope.of(eventType, "ORDER", aggregateId, traceId, payload);
        try {
            String json = objectMapper.writeValueAsString(envelope);
            outboxRepository.save(new PaymentOutboxEvent(
                    envelope.getEventId(),
                    "ORDER",
                    aggregateId,
                    eventType,
                    KafkaTopics.PAYMENT_EVENTS,
                    json
            ));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize payment outbox event " + eventType, ex);
        }
    }
}