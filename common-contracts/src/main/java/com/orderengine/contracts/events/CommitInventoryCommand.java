package com.orderengine.contracts.events;

import java.util.UUID;

public class CommitInventoryCommand {

    private UUID orderId;
    private String reservationId;

    public CommitInventoryCommand() {
    }

    public CommitInventoryCommand(UUID orderId, String reservationId) {
        this.orderId = orderId;
        this.reservationId = reservationId;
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
}