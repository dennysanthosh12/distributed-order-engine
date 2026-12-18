package com.orderengine.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderengine.order.model.IdempotencyRecord;
import com.orderengine.order.repository.IdempotencyRecordRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(IdempotencyRecordRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public String computeRequestHash(String method, String path, Object requestBody) {
        try {
            String canonicalBody = objectMapper.writeValueAsString(requestBody);
            String raw = method.toUpperCase() + ":" + path + ":" + canonicalBody;
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Failed to compute idempotency request hash", ex);
        }
    }

    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> checkExisting(String principalId, String idempotencyKey, String requestHash) {
        Optional<IdempotencyRecord> existing =
                repository.findByPrincipalIdAndIdempotencyKey(principalId, idempotencyKey);

        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            if (record.getExpiresAt().isBefore(Instant.now())) {
                return Optional.empty();
            }
            if (!record.getRequestHash().equals(requestHash)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency-Key was already used with a different request payload"
                );
            }
            return Optional.of(record);
        }
        return Optional.empty();
    }

    @Transactional
    public void saveRecord(
            String principalId,
            String idempotencyKey,
            String requestHash,
            int statusCode,
            Object responseBody) {
        try {
            String json = objectMapper.writeValueAsString(responseBody);
            repository.findByPrincipalIdAndIdempotencyKey(principalId, idempotencyKey)
                    .ifPresent(existing -> {
                        repository.delete(existing);
                        repository.flush();
                    });
            IdempotencyRecord record = new IdempotencyRecord(
                    principalId,
                    idempotencyKey,
                    requestHash,
                    statusCode,
                    json,
                    Instant.now().plus(24, ChronoUnit.HOURS)
            );
            repository.save(record);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize idempotency response body", ex);
        }
    }
}
