package com.orderengine.order.service;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderengine.contracts.events.EventEnvelope;
import com.orderengine.contracts.events.InventoryRejectedEvent;
import com.orderengine.contracts.events.InventoryReservedEvent;
import com.orderengine.contracts.events.KafkaTopics;
import com.orderengine.contracts.events.PaymentAuthorizedEvent;
import com.orderengine.contracts.events.PaymentFailedEvent;
import com.orderengine.order.service.OrderSagaOrchestrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class SagaEventsConsumer {

    private static final Logger log = LoggerFactory.getLogger(SagaEventsConsumer.class);

    private final ObjectMapper objectMapper;
    private final OrderSagaOrchestrator orchestrator;

    public SagaEventsConsumer(ObjectMapper objectMapper, OrderSagaOrchestrator orchestrator) {
        this.objectMapper = objectMapper;
        this.orchestrator = orchestrator;
    }

    @KafkaListener(
            topics = {KafkaTopics.INVENTORY_EVENTS, KafkaTopics.PAYMENT_EVENTS},
            groupId = "order-service-group"
    )
    public void onSagaEvent(
            String message,
            @Header(name = "eventType", required = false) byte[] eventTypeHeader) throws Exception {

        JsonNode root = objectMapper.readTree(message);
        String eventType = eventTypeHeader != null
                ? new String(eventTypeHeader, StandardCharsets.UTF_8)
                : root.path("eventType").asText();

        UUID eventId = UUID.fromString(root.path("eventId").asText());

        switch (eventType) {
            case "InventoryReservedEvent" -> {
                EventEnvelope<InventoryReservedEvent> env = objectMapper.readValue(
                        message, new TypeReference<EventEnvelope<InventoryReservedEvent>>() {});
                orchestrator.onInventoryReserved(eventId, env.getPayload());
            }
            case "InventoryRejectedEvent" -> {
                EventEnvelope<InventoryRejectedEvent> env = objectMapper.readValue(
                        message, new TypeReference<EventEnvelope<InventoryRejectedEvent>>() {});
                orchestrator.onInventoryRejected(eventId, env.getPayload());
            }
            case "PaymentAuthorizedEvent" -> {
                EventEnvelope<PaymentAuthorizedEvent> env = objectMapper.readValue(
                        message, new TypeReference<EventEnvelope<PaymentAuthorizedEvent>>() {});
                orchestrator.onPaymentAuthorized(eventId, env.getPayload());
            }
            case "PaymentFailedEvent" -> {
                EventEnvelope<PaymentFailedEvent> env = objectMapper.readValue(
                        message, new TypeReference<EventEnvelope<PaymentFailedEvent>>() {});
                orchestrator.onPaymentFailed(eventId, env.getPayload());
            }
            default -> log.debug("Ignoring unknown saga eventType={}", eventType);
        }
    }
}
