package com.orderengine.inventory.dto;

import com.orderengine.inventory.model.InventoryItem;

import java.time.Instant;

public class SkuResponse {

    private String skuId;
    private long totalQuantity;
    private long availableQuantity;
    private long reservedQuantity;
    private int holdTtlSeconds;
    private Instant updatedAt;

    public SkuResponse() {
    }

    public SkuResponse(
            String skuId,
            long totalQuantity,
            long availableQuantity,
            long reservedQuantity,
            int holdTtlSeconds,
            Instant updatedAt) {
        this.skuId = skuId;
        this.totalQuantity = totalQuantity;
        this.availableQuantity = availableQuantity;
        this.reservedQuantity = reservedQuantity;
        this.holdTtlSeconds = holdTtlSeconds;
        this.updatedAt = updatedAt;
    }

    public static SkuResponse from(InventoryItem item) {
        return new SkuResponse(
                item.getSkuId(),
                item.getTotalQuantity(),
                item.getAvailableQuantity(),
                item.getReservedQuantity(),
                item.getHoldTtlSeconds(),
                item.getUpdatedAt()
        );
    }

    public String getSkuId() {
        return skuId;
    }

    public void setSkuId(String skuId) {
        this.skuId = skuId;
    }

    public long getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(long totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public long getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(long availableQuantity) {
        this.availableQuantity = availableQuantity;
    }

    public long getReservedQuantity() {
        return reservedQuantity;
    }

    public void setReservedQuantity(long reservedQuantity) {
        this.reservedQuantity = reservedQuantity;
    }

    public int getHoldTtlSeconds() {
        return holdTtlSeconds;
    }

    public void setHoldTtlSeconds(int holdTtlSeconds) {
        this.holdTtlSeconds = holdTtlSeconds;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}