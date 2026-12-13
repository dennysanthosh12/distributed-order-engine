package com.orderengine.order.dto;

import com.orderengine.order.model.Order;
import com.orderengine.order.model.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class OrderResponse {

    private final UUID orderId;
    private final String customerId;
    private final OrderStatus status;
    private final long totalAmountCents;
    private final String currency;
    private final String failureReason;
    private final List<OrderItemDto> items;
    private final Instant createdAt;
    private final Instant updatedAt;

    public OrderResponse(
            UUID orderId,
            String customerId,
            OrderStatus status,
            long totalAmountCents,
            String currency,
            String failureReason,
            List<OrderItemDto> items,
            Instant createdAt,
            Instant updatedAt) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.status = status;
        this.totalAmountCents = totalAmountCents;
        this.currency = currency;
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
                order.getStatus(),
                order.getTotalAmountCents(),
                order.getCurrency(),
                order.getFailureReason(),
                itemDtos,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public long getTotalAmountCents() {
        return totalAmountCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public List<OrderItemDto> getItems() {
        return items;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}