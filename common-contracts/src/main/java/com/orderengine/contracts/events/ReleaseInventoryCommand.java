package com.orderengine.contracts.events;

import java.util.UUID;

public class ReleaseInventoryCommand {

    private UUID orderId;
    private String reservationId;
    private String reason;

    public ReleaseInventoryCommand() {
    }

    public ReleaseInventoryCommand(UUID orderId, String reservationId, String reason) {
        this.orderId = orderId;
        this.reservationId = reservationId;
        this.reason = reason;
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

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}