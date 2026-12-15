package com.orderengine.contracts.events;

import java.time.Instant;
import java.util.UUID;

public class InventoryReservedEvent {

    private UUID orderId;
    private String reservationId;
    private Instant expiresAt;

    public InventoryReservedEvent() {
    }

    public InventoryReservedEvent(UUID orderId, String reservationId, Instant expiresAt) {
        this.orderId = orderId;
        this.reservationId = reservationId;
        this.expiresAt = expiresAt;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public String getReservationId() {
        return reservationId;
    }

    public void setReservationId(String reservationId) {
        this.reservationId = reservationId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }
}