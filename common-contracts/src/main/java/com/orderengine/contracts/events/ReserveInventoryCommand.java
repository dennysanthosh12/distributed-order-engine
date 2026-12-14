package com.orderengine.contracts.events;

import java.util.List;
import java.util.UUID;

public class ReserveInventoryCommand {

    private UUID orderId;
    private String customerId;
    private long totalAmountCents;
    private String currency;
    private List<Item> items;

    public ReserveInventoryCommand() {}

    public ReserveInventoryCommand(
            UUID orderId,
            String customerId,
            long totalAmountCents,
            String currency,
            List<Item> items)
    {
        this.orderId = orderId;
        this.customerId = customerId;
        this.totalAmountCents = totalAmountCents;
        this.currency = currency;
        this.items = items;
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

    public List<Item> getItems() {
        return items;
    }

    public void setItems(List<Item> items) {
        this.items = items;
    }

    public static class Item {

        private String skuId;
        private int quantity;
        private long unitPriceCents;

        public Item() {
        }

        public Item(String skuId, int quantity, long unitPriceCents) {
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
}