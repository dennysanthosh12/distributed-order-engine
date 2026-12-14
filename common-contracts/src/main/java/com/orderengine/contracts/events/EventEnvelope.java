package com.orderengine.contracts.events;

import java.time.Instant;
import java.util.UUID;

public class EventEnvelope<T> {

    private UUID eventId;
    private String eventType;
    private String aggregateType;
    private String aggregateId;
    private String traceId;
    private Instant occurredAt;
    private T payload;

    public EventEnvelope() {}

    public EventEnvelope(
            UUID eventId,
            String eventType,
            String aggregateType,
            String aggregateId,
            String traceId,
            Instant occurredAt,
            T payload) 
    {
        this.eventId = eventId;
        this.eventType = eventType;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.traceId = traceId;
        this.occurredAt = occurredAt;
        this.payload = payload;
    }

    public static <T> EventEnvelope<T> of(
            String eventType,
            String aggregateType,
            String aggregateId,
            String traceId,
            T payload) {
        return new EventEnvelope<>(
                UUID.randomUUID(),
                eventType,
                aggregateType,
                aggregateId,
                traceId,
                Instant.now(),
                payload
        );
    }

    public UUID getEventId() {
        return eventId;
    }

    public void setEventId(UUID eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getAggregateType() {
        return aggregateType;
    }

    public void setAggregateType(String aggregateType) {
        this.aggregateType = aggregateType;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public void setAggregateId(String aggregateId) {
        this.aggregateId = aggregateId;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }

    public T getPayload() {
        return payload;
    }

    public void setPayload(T payload) {
        this.payload = payload;
    }
}