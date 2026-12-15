package com.orderengine.order.dto;

import com.orderengine.order.model.Order;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class OrderResponse {

    private UUID orderId;
    private String customerId;
    private String status;
    private long totalAmountCents;
    private String currency;
    private String reservationId;
    private String paymentId;
    private String failureReason;
    private List<OrderItemDto> items;
    private Instant createdAt;
    private Instant updatedAt;

    public OrderResponse() {
    }

    public OrderResponse(
            UUID orderId,
            String customerId,
            String status,
            long totalAmountCents,
            String currency,
            String reservationId,
            String paymentId,
            String failureReason,
            List<OrderItemDto> items,
            Instant createdAt,
            Instant updatedAt) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.status = status;
        this.totalAmountCents = totalAmountCents;
        this.currency = currency;
        this.reservationId = reservationId;
        this.paymentId = paymentId;
        this.failureReason = failureReason;
        this.items = items;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static OrderResponse from(Order order) {
        List<OrderItemDto> itemDtos = order.getItems().stream()
                .map(i -> new OrderItemDto(i.getSkuId(), i.getQuantity(), i.getUnitPriceCents()))
                .toList();
        return new OrderResponse(
                order.getOrderId(),
                order.getCustomerId(),
                order.getStatus().name(),
                order.getTotalAmountCents(),
                order.getCurrency(),
                order.getReservationId(),
                order.getPaymentId(),
                order.getFailureReason(),
                itemDtos,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getTotalAmountCents() {
        return totalAmountCents;
    }

    public void setTotalAmountCents(long totalAmountCents) {
        this.totalAmountCents = totalAmountCents;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getReservationId() {
        return reservationId;
    }

    public void setReservationId(String reservationId) {
        this.reservationId = reservationId;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(String paymentId) {
        this.paymentId = paymentId;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public List<OrderItemDto> getItems() {
        return items;
    }

    public void setItems(List<OrderItemDto> items) {
        this.items = items;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}