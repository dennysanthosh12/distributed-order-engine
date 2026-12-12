package com.orderengine.inventory.dto;
import com.orderengine.inventory.model.InventoryItem;
import java.time.Instant;
import java.util.Objects;

public class SkuResponse {

    private final String skuId;
    private final int totalQuantity;
    private final int availableQuantity;
    private final int reservedQuantity;
    private final int holdTtlSeconds;
    private final Instant updatedAt;

    public SkuResponse(
            String skuId,
            int totalQuantity,
            int availableQuantity,
            int reservedQuantity,
            int holdTtlSeconds,
            Instant updatedAt)
    {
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

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public int getHoldTtlSeconds() {
        return holdTtlSeconds;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

}
