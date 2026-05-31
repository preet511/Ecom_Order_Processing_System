package com.ecommerce.orderprocessing.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class IdempotencyService {

    private static final String IDEMPOTENCY_KEY_PREFIX = "idempotency:orders:";

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration idempotencyTtl;

    public IdempotencyService(
            StringRedisTemplate stringRedisTemplate,
            ObjectMapper objectMapper,
            @Value("${app.idempotency.ttl:24h}") Duration idempotencyTtl
    ) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.idempotencyTtl = idempotencyTtl;
    }

    public String buildRedisKey(String idempotencyKey) {
        return IDEMPOTENCY_KEY_PREFIX + idempotencyKey;
    }

    public String normalizeKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return null;
        }
        return idempotencyKey.trim();
    }

    public String calculateRequestHash(byte[] requestBody) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(requestBody));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Request body could not be hashed for idempotency", exception);
        }
    }

    public IdempotencyEntry find(String redisKey) {
        String storedValue = stringRedisTemplate.opsForValue().get(redisKey);
        if (storedValue == null || storedValue.isBlank()) {
            return null;
        }

        try {
            return objectMapper.readValue(storedValue, IdempotencyEntry.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored idempotency data could not be read", exception);
        }
    }

    public boolean reserve(String redisKey, String requestHash) {
        IdempotencyEntry entry = IdempotencyEntry.inProgress(requestHash);
        return Boolean.TRUE.equals(stringRedisTemplate.opsForValue().setIfAbsent(
                redisKey,
                toJson(entry),
                idempotencyTtl
        ));
    }

    public void saveCompleted(String redisKey, String requestHash, int httpStatus, String responseBody) {
        IdempotencyEntry entry = IdempotencyEntry.completed(requestHash, httpStatus, responseBody);
        stringRedisTemplate.opsForValue().set(redisKey, toJson(entry), idempotencyTtl);
    }

    public void release(String redisKey) {
        stringRedisTemplate.delete(redisKey);
    }

    private String toJson(IdempotencyEntry entry) {
        try {
            return objectMapper.writeValueAsString(entry);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Idempotency data could not be serialized", exception);
        }
    }

    public record IdempotencyEntry(
            String status,
            String requestHash,
            Integer httpStatus,
            String responseBody
    ) {
        private static final String IN_PROGRESS = "IN_PROGRESS";
        private static final String COMPLETED = "COMPLETED";

        public static IdempotencyEntry inProgress(String requestHash) {
            return new IdempotencyEntry(IN_PROGRESS, requestHash, null, null);
        }

        public static IdempotencyEntry completed(String requestHash, int httpStatus, String responseBody) {
            return new IdempotencyEntry(COMPLETED, requestHash, httpStatus, responseBody);
        }

        public boolean isCompleted() {
            return COMPLETED.equals(status);
        }
    }
}
