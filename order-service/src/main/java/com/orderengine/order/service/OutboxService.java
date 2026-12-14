package com.orderengine.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderengine.contracts.events.EventEnvelope;
import com.orderengine.order.model.OutboxEvent;
import com.orderengine.order.repository.OutboxEventRepository;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventRepository outboxEventRepository, ObjectMapper objectMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public <T> void enqueue(
            String topic,
            String aggregateType,
            String aggregateId,
            String eventType,
            T payload) {

        String traceId = MDC.get("traceId");
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }

        EventEnvelope<T> envelope = EventEnvelope.of(
                eventType,
                aggregateType,
                aggregateId,
                traceId,
                payload
        );

        try {
            String jsonPayload = objectMapper.writeValueAsString(envelope);
            OutboxEvent event = new OutboxEvent(
                    envelope.getEventId(),
                    aggregateType,
                    aggregateId,
                    eventType,
                    topic,
                    jsonPayload
            );
            outboxEventRepository.save(event);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox event payload for " + eventType, ex);
        }
    }
}