package com.orderengine.contracts.events;

import java.util.UUID;

public class InventoryRejectedEvent {

    private UUID orderId;
    private String reason;

    public InventoryRejectedEvent() {
    }

    public InventoryRejectedEvent(UUID orderId, String reason) {
        this.orderId = orderId;
        this.reason = reason;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}