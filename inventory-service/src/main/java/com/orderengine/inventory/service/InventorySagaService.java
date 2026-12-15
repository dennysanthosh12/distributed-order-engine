package com.orderengine.inventory.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderengine.contracts.events.CommitInventoryCommand;
import com.orderengine.contracts.events.EventEnvelope;
import com.orderengine.contracts.events.InventoryRejectedEvent;
import com.orderengine.contracts.events.InventoryReservedEvent;
import com.orderengine.contracts.events.KafkaTopics;
import com.orderengine.contracts.events.ReleaseInventoryCommand;
import com.orderengine.contracts.events.ReserveInventoryCommand;
import com.orderengine.inventory.model.InventoryItem;
import com.orderengine.inventory.model.InventoryOutboxEvent;
import com.orderengine.inventory.model.ProcessedEvent;
import com.orderengine.inventory.model.StockReservation;
import com.orderengine.inventory.model.StockReservationItem;
import com.orderengine.inventory.repository.InventoryItemRepository;
import com.orderengine.inventory.repository.InventoryOutboxRepository;
import com.orderengine.inventory.repository.ProcessedEventRepository;
import com.orderengine.inventory.repository.StockReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class InventorySagaService {

    private static final Logger log = LoggerFactory.getLogger(InventorySagaService.class);

    private final InventoryItemRepository inventoryItemRepository;
    private final StockReservationRepository reservationRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final InventoryOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public InventorySagaService(
            InventoryItemRepository inventoryItemRepository,
            StockReservationRepository reservationRepository,
            ProcessedEventRepository processedEventRepository,
            InventoryOutboxRepository outboxRepository,
            ObjectMapper objectMapper) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.reservationRepository = reservationRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void handleReserve(UUID eventId, String traceId, ReserveInventoryCommand command) {
        if (processedEventRepository.existsById(eventId)) {
            log.info("Duplicate ReserveInventoryCommand ignored [eventId={}]", eventId);
            return;
        }
        processedEventRepository.save(new ProcessedEvent(eventId, "ReserveInventoryCommand"));

        // Sort by skuId to prevent row-lock deadlocks on multi-item orders
        List<ReserveInventoryCommand.Item> sortedItems = command.getItems().stream()
                .sorted(Comparator.comparing(ReserveInventoryCommand.Item::getSkuId))
                .toList();

        int minHoldSeconds = 300;
        for (ReserveInventoryCommand.Item reqItem : sortedItems) {
            InventoryItem item = inventoryItemRepository.findByIdForUpdate(reqItem.getSkuId())
                    .orElse(null);
            if (item == null) {
                enqueueOutbox(command.getOrderId().toString(), "InventoryRejectedEvent", traceId,
                        new InventoryRejectedEvent(command.getOrderId(), "SKU_NOT_FOUND: " + reqItem.getSkuId()));
                return;
            }
            if (item.getAvailableQuantity() < reqItem.getQuantity()) {
                enqueueOutbox(command.getOrderId().toString(), "InventoryRejectedEvent", traceId,
                        new InventoryRejectedEvent(command.getOrderId(), "INSUFFICIENT_STOCK: " + reqItem.getSkuId()));
                return;
            }
            minHoldSeconds = Math.min(minHoldSeconds, item.getHoldTtlSeconds());
        }

        String reservationId = "res_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Instant expiresAt = Instant.now().plus(minHoldSeconds, ChronoUnit.SECONDS);
        StockReservation reservation = new StockReservation(reservationId, command.getOrderId(), expiresAt);

        for (ReserveInventoryCommand.Item reqItem : sortedItems) {
            InventoryItem item = inventoryItemRepository.findByIdForUpdate(reqItem.getSkuId()).orElseThrow();
            item.setAvailableQuantity(item.getAvailableQuantity() - reqItem.getQuantity());
            item.setReservedQuantity(item.getReservedQuantity() + reqItem.getQuantity());
            inventoryItemRepository.save(item);
            reservation.addItem(reqItem.getSkuId(), reqItem.getQuantity());
        }

        reservationRepository.save(reservation);

        enqueueOutbox(command.getOrderId().toString(), "InventoryReservedEvent", traceId,
                new InventoryReservedEvent(command.getOrderId(), reservationId, expiresAt));

        log.info("Reserved inventory [orderId={}, reservationId={}]", command.getOrderId(), reservationId);
    }

    @Transactional
    public void handleCommit(UUID eventId, CommitInventoryCommand command) {
        if (processedEventRepository.existsById(eventId)) {
            return;
        }
        processedEventRepository.save(new ProcessedEvent(eventId, "CommitInventoryCommand"));

        StockReservation reservation = reservationRepository.findWithItemsByOrderId(command.getOrderId())
                .orElse(null);
        if (reservation == null || !"RESERVED".equals(reservation.getStatus())) {
            log.warn("No active RESERVED hold found to commit [orderId={}]", command.getOrderId());
            return;
        }

        for (StockReservationItem resItem : reservation.getItems()) {
            InventoryItem item = inventoryItemRepository.findByIdForUpdate(resItem.getSkuId()).orElseThrow();
            item.setReservedQuantity(Math.max(0, item.getReservedQuantity() - resItem.getQuantity()));
            item.setTotalQuantity(Math.max(0, item.getTotalQuantity() - resItem.getQuantity()));
            inventoryItemRepository.save(item);
        }

        reservation.setStatus("COMMITTED");
        reservationRepository.save(reservation);
        log.info("Committed inventory reservation [orderId={}, reservationId={}]",
                command.getOrderId(), reservation.getReservationId());
    }

    @Transactional
    public void handleRelease(UUID eventId, ReleaseInventoryCommand command) {
        if (processedEventRepository.existsById(eventId)) {
            return;
        }
        processedEventRepository.save(new ProcessedEvent(eventId, "ReleaseInventoryCommand"));

        StockReservation reservation = reservationRepository.findWithItemsByOrderId(command.getOrderId())
                .orElse(null);
        if (reservation == null || !"RESERVED".equals(reservation.getStatus())) {
            log.warn("No active RESERVED hold found to release [orderId={}]", command.getOrderId());
            return;
        }

        for (StockReservationItem resItem : reservation.getItems()) {
            InventoryItem item = inventoryItemRepository.findByIdForUpdate(resItem.getSkuId()).orElseThrow();
            item.setReservedQuantity(Math.max(0, item.getReservedQuantity() - resItem.getQuantity()));
            item.setAvailableQuantity(item.getAvailableQuantity() + resItem.getQuantity());
            inventoryItemRepository.save(item);
        }

        reservation.setStatus("RELEASED");
        reservationRepository.save(reservation);
        log.info("Released inventory reservation [orderId={}, reservationId={}, reason={}]",
                command.getOrderId(), reservation.getReservationId(), command.getReason());
    }

    private <T> void enqueueOutbox(String aggregateId, String eventType, String traceId, T payload) {
        EventEnvelope<T> envelope = EventEnvelope.of(eventType, "ORDER", aggregateId, traceId, payload);
        try {
            String json = objectMapper.writeValueAsString(envelope);
            outboxRepository.save(new InventoryOutboxEvent(
                    envelope.getEventId(),
                    "ORDER",
                    aggregateId,
                    eventType,
                    KafkaTopics.INVENTORY_EVENTS,
                    json
            ));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize inventory outbox event " + eventType, ex);
        }
    }
}