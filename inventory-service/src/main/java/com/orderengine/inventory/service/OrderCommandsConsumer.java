package com.orderengine.inventory.service;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderengine.contracts.events.CommitInventoryCommand;
import com.orderengine.contracts.events.EventEnvelope;
import com.orderengine.contracts.events.KafkaTopics;
import com.orderengine.contracts.events.ReleaseInventoryCommand;
import com.orderengine.contracts.events.ReserveInventoryCommand;
import com.orderengine.inventory.service.InventorySagaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class OrderCommandsConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderCommandsConsumer.class);

    private final ObjectMapper objectMapper;
    private final InventorySagaService inventorySagaService;

    public OrderCommandsConsumer(ObjectMapper objectMapper, InventorySagaService inventorySagaService) {
        this.objectMapper = objectMapper;
        this.inventorySagaService = inventorySagaService;
    }

    @KafkaListener(topics = KafkaTopics.ORDER_COMMANDS, groupId = "inventory-service-group")
    public void onOrderCommand(
            String message,
            @Header(name = "eventType", required = false) byte[] eventTypeHeader) throws Exception {

        JsonNode root = objectMapper.readTree(message);
        String eventType = eventTypeHeader != null
                ? new String(eventTypeHeader, StandardCharsets.UTF_8)
                : root.path("eventType").asText();

        UUID eventId = UUID.fromString(root.path("eventId").asText());
        String traceId = root.path("traceId").asText();

        switch (eventType) {
            case "ReserveInventoryCommand" -> {
                EventEnvelope<ReserveInventoryCommand> env = objectMapper.readValue(
                        message, new TypeReference<EventEnvelope<ReserveInventoryCommand>>() {});
                inventorySagaService.handleReserve(eventId, traceId, env.getPayload());
            }
            case "CommitInventoryCommand" -> {
                EventEnvelope<CommitInventoryCommand> env = objectMapper.readValue(
                        message, new TypeReference<EventEnvelope<CommitInventoryCommand>>() {});
                inventorySagaService.handleCommit(eventId, env.getPayload());
            }
            case "ReleaseInventoryCommand" -> {
                EventEnvelope<ReleaseInventoryCommand> env = objectMapper.readValue(
                        message, new TypeReference<EventEnvelope<ReleaseInventoryCommand>>() {});
                inventorySagaService.handleRelease(eventId, env.getPayload());
            }
            default -> log.debug("Ignoring command not targeted at inventory-service: {}", eventType);
        }
    }
}
