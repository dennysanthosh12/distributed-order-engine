package com.orderengine.relay.service;

import com.orderengine.relay.model.OutboxRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class OutboxPollingRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxPollingRelay.class);

    private static final String SELECT_PENDING_SQL = """
            SELECT event_id, aggregate_type, aggregate_id, event_type, topic, payload::text AS payload, retry_count
            FROM outbox_events
            WHERE status = 'PENDING'
            ORDER BY created_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """;

    private static final String MARK_PUBLISHED_SQL = """
            UPDATE outbox_events
            SET status = 'PUBLISHED', published_at = NOW()
            WHERE event_id = :eventId
            """;

    private static final String MARK_RETRY_OR_FAILED_SQL = """
            UPDATE outbox_events
            SET retry_count = retry_count + 1,
                status = CASE WHEN retry_count + 1 >= :maxRetries THEN 'FAILED' ELSE 'PENDING' END
            WHERE event_id = :eventId
            """;

    private final NamedParameterJdbcTemplate ordersJdbc;
    private final TransactionTemplate ordersTx;
    private final NamedParameterJdbcTemplate inventoryJdbc;
    private final TransactionTemplate inventoryTx;
    private final NamedParameterJdbcTemplate paymentsJdbc;
    private final TransactionTemplate paymentsTx;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${outbox.relay.batch-size:50}")
    private int batchSize;

    @Value("${outbox.relay.max-retries:5}")
    private int maxRetries;

    public OutboxPollingRelay(
            @Qualifier("ordersJdbc") NamedParameterJdbcTemplate ordersJdbc,
            @Qualifier("ordersTx") TransactionTemplate ordersTx,
            @Qualifier("inventoryJdbc") NamedParameterJdbcTemplate inventoryJdbc,
            @Qualifier("inventoryTx") TransactionTemplate inventoryTx,
            @Qualifier("paymentsJdbc") NamedParameterJdbcTemplate paymentsJdbc,
            @Qualifier("paymentsTx") TransactionTemplate paymentsTx,
            KafkaTemplate<String, String> kafkaTemplate) {
        this.ordersJdbc = ordersJdbc;
        this.ordersTx = ordersTx;
        this.inventoryJdbc = inventoryJdbc;
        this.inventoryTx = inventoryTx;
        this.paymentsJdbc = paymentsJdbc;
        this.paymentsTx = paymentsTx;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.poll-interval-ms:500}")
    public void pollAllOutboxes() {
        pollDatabase("orders_db", ordersJdbc, ordersTx);
        pollDatabase("inventory_db", inventoryJdbc, inventoryTx);
        pollDatabase("payments_db", paymentsJdbc, paymentsTx);
    }

    private void pollDatabase(String dbLabel, NamedParameterJdbcTemplate jdbc, TransactionTemplate tx) {
        try {
            tx.executeWithoutResult(status -> {
                List<OutboxRecord> batch = jdbc.query(
                        SELECT_PENDING_SQL,
                        new MapSqlParameterSource("batchSize", batchSize),
                        (rs, rowNum) -> new OutboxRecord(
                                rs.getObject("event_id", UUID.class),
                                rs.getString("aggregate_type"),
                                rs.getString("aggregate_id"),
                                rs.getString("event_type"),
                                rs.getString("topic"),
                                rs.getString("payload"),
                                rs.getInt("retry_count")
                        )
                );

                for (OutboxRecord record : batch) {
                    publishSingle(dbLabel, jdbc, record);
                }
            });
        } catch (Exception ex) {
            // Table may not exist yet before a service's Flyway V1 runs
            log.debug("Skipping poll for {} ({})", dbLabel, ex.getMessage());
        }
    }

    private void publishSingle(String dbLabel, NamedParameterJdbcTemplate jdbc, OutboxRecord record) {
        try {
            ProducerRecord<String, String> producerRecord = new ProducerRecord<>(
                    record.getTopic(),
                    record.getAggregateId(),
                    record.getPayload()
            );
            producerRecord.headers().add("eventId", record.getEventId().toString().getBytes(StandardCharsets.UTF_8));
            producerRecord.headers().add("eventType", record.getEventType().getBytes(StandardCharsets.UTF_8));

            kafkaTemplate.send(producerRecord).get(5, TimeUnit.SECONDS);

            jdbc.update(MARK_PUBLISHED_SQL, new MapSqlParameterSource("eventId", record.getEventId()));
            log.info("Relayed outbox event [db={}, topic={}, eventType={}, aggregateId={}, eventId={}]",
                    dbLabel, record.getTopic(), record.getEventType(), record.getAggregateId(), record.getEventId());
        } catch (Exception ex) {
            log.error("Failed to publish outbox event [db={}, eventId={}, attempt={}]",
                    dbLabel, record.getEventId(), record.getRetryCount() + 1, ex);
            jdbc.update(MARK_RETRY_OR_FAILED_SQL, new MapSqlParameterSource()
                    .addValue("eventId", record.getEventId())
                    .addValue("maxRetries", maxRetries));
        }
    }
}