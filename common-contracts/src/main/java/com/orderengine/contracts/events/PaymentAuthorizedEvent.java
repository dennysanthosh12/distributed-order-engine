package com.orderengine.contracts.events;

import java.time.Instant;
import java.util.UUID;

public class PaymentAuthorizedEvent {

    private UUID orderId;
    private String paymentId;
    private String providerReference;
    private Instant authorizedAt;

    public PaymentAuthorizedEvent() {
    }

    public PaymentAuthorizedEvent(
            UUID orderId,
            String paymentId,
            String providerReference,
            Instant authorizedAt) {
        this.orderId = orderId;
        this.paymentId = paymentId;
        this.providerReference = providerReference;
        this.authorizedAt = authorizedAt;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(String paymentId) {
        this.paymentId = paymentId;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public void setProviderReference(String providerReference) {
        this.providerReference = providerReference;
    }

    public Instant getAuthorizedAt() {
        return authorizedAt;
    }

    public void setAuthorizedAt(Instant authorizedAt) {
        this.authorizedAt = authorizedAt;
    }
}