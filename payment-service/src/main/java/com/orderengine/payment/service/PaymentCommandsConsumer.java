package com.orderengine.payment.service;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderengine.contracts.events.AuthorizePaymentCommand;
import com.orderengine.contracts.events.EventEnvelope;
import com.orderengine.contracts.events.KafkaTopics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class PaymentCommandsConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentCommandsConsumer.class);

    private final ObjectMapper objectMapper;
    private final PaymentSagaService paymentSagaService;

    public PaymentCommandsConsumer(ObjectMapper objectMapper, PaymentSagaService paymentSagaService) {
        this.objectMapper = objectMapper;
        this.paymentSagaService = paymentSagaService;
    }

    @KafkaListener(topics = KafkaTopics.ORDER_COMMANDS, groupId = "payment-service-group")
    public void onOrderCommand(
            String message,
            @Header(name = "eventType", required = false) byte[] eventTypeHeader) throws Exception {

        JsonNode root = objectMapper.readTree(message);
        String eventType = eventTypeHeader != null
                ? new String(eventTypeHeader, StandardCharsets.UTF_8)
                : root.path("eventType").asText();

        if (!"AuthorizePaymentCommand".equals(eventType)) {
            return;
        }

        UUID eventId = UUID.fromString(root.path("eventId").asText());
        String traceId = root.path("traceId").asText();

        EventEnvelope<AuthorizePaymentCommand> env = objectMapper.readValue(
                message, new TypeReference<EventEnvelope<AuthorizePaymentCommand>>() {});
        paymentSagaService.handleAuthorizePayment(eventId, traceId, env.getPayload());
    }
}
