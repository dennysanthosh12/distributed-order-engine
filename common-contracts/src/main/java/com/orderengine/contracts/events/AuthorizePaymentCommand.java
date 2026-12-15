package com.orderengine.contracts.events;

import java.util.UUID;

public class AuthorizePaymentCommand {

    private UUID orderId;
    private String customerId;
    private long amountCents;
    private String currency;
    private String paymentMethodToken;

    public AuthorizePaymentCommand() {
    }

    public AuthorizePaymentCommand(
            UUID orderId,
            String customerId,
            long amountCents,
            String currency,
            String paymentMethodToken) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.amountCents = amountCents;
        this.currency = currency;
        this.paymentMethodToken = paymentMethodToken;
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

    public long getAmountCents() {
        return amountCents;
    }

    public void setAmountCents(long amountCents) {
        this.amountCents = amountCents;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getPaymentMethodToken() {
        return paymentMethodToken;
    }

    public void setPaymentMethodToken(String paymentMethodToken) {
        this.paymentMethodToken = paymentMethodToken;
    }
}