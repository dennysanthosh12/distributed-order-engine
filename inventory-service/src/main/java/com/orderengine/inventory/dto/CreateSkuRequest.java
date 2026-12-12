package com.orderengine.inventory.dto;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class CreateSkuRequest {

    @NotBlank(message = "skuId is required")
    private String skuId;

    @Min(value = 0, message = "totalQuantity cannot be negative")
    private int totalQuantity;

    @Min(value = 1, message = "holdTtlSeconds must be at least 1")
    private Integer holdTtlSeconds;

    public CreateSkuRequest() {
    }

    public CreateSkuRequest(String skuId, int totalQuantity, Integer holdTtlSeconds) {
        this.skuId = skuId;
        this.totalQuantity = totalQuantity;
        this.holdTtlSeconds = holdTtlSeconds;
    }

    public int resolvedHoldTtlSeconds() {
        return holdTtlSeconds != null ? holdTtlSeconds : 300;
    }

    public String getSkuId() {
        return skuId;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public Integer getHoldTtlSeconds() {
        return holdTtlSeconds;
    }

}