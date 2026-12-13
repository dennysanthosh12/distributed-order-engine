package com.orderengine.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class OrderItemDto {

    @NotBlank(message = "skuId is required")
    private String skuId;

    @Min(value = 1, message = "quantity must be at least 1")
    private int quantity;

    @Min(value = 1, message = "unitPriceCents must be positive")
    private long unitPriceCents;

    public OrderItemDto() {
    }

    public OrderItemDto(String skuId, int quantity, long unitPriceCents) {
        this.skuId = skuId;
        this.quantity = quantity;
        this.unitPriceCents = unitPriceCents;
    }

    public String getSkuId() {
        return skuId;
    }

    public void setSkuId(String skuId) {
        this.skuId = skuId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public long getUnitPriceCents() {
        return unitPriceCents;
    }

    public void setUnitPriceCents(long unitPriceCents) {
        this.unitPriceCents = unitPriceCents;
    }
}