package com.orderengine.order.model;

public enum OrderStatus {
    PENDING,
    INVENTORY_RESERVED,
    PAYMENT_AUTHORIZED,
    CONFIRMED,
    CANCELLATION_PENDING,
    CANCELLED,
    FAILED
}