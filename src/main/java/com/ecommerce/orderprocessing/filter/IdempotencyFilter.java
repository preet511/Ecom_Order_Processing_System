package com.ecommerce.orderprocessing.filter;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import com.ecommerce.orderprocessing.dto.response.ApiErrorResponse;
import com.ecommerce.orderprocessing.service.IdempotencyService;
import com.ecommerce.orderprocessing.service.IdempotencyService.IdempotencyEntry;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public IdempotencyFilter(IdempotencyService idempotencyService, ObjectMapper objectMapper) {
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod())
                || !"/api/v1/orders".equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String normalizedKey = idempotencyService.normalizeKey(request.getHeader(IDEMPOTENCY_HEADER));
        if (normalizedKey == null) {
            writeErrorResponse(
                    response,
                    request.getRequestURI(),
                    HttpStatus.BAD_REQUEST,
                    "Missing required request header",
                    List.of(IDEMPOTENCY_HEADER + ": header is required")
            );
            return;
        }

        CachedBodyHttpServletRequest wrappedRequest = new CachedBodyHttpServletRequest(request);
        String requestHash = idempotencyService.calculateRequestHash(wrappedRequest.getCachedBody());
        String redisKey = idempotencyService.buildRedisKey(normalizedKey);

        IdempotencyEntry existingEntry = idempotencyService.find(redisKey);
        if (existingEntry != null) {
            handleExistingEntry(existingEntry, requestHash, request, response);
            return;
        }

        boolean reserved = idempotencyService.reserve(redisKey, requestHash);
        if (!reserved) {
            IdempotencyEntry concurrentEntry = idempotencyService.find(redisKey);
            if (concurrentEntry != null) {
                handleExistingEntry(concurrentEntry, requestHash, request, response);
                return;
            }

            writeErrorResponse(
                    response,
                    request.getRequestURI(),
                    HttpStatus.CONFLICT,
                    "Idempotency request could not be reserved",
                    List.of("Retry the request with the same Idempotency-Key")
            );
            return;
        }

        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
        try {
            filterChain.doFilter(wrappedRequest, wrappedResponse);

            if (wrappedResponse.getStatus() >= 200 && wrappedResponse.getStatus() < 300) {
                String responseBody = new String(
                        wrappedResponse.getContentAsByteArray(),
                        resolveResponseCharset(wrappedResponse)
                );
                idempotencyService.saveCompleted(redisKey, requestHash, wrappedResponse.getStatus(), responseBody);
            } else {
                idempotencyService.release(redisKey);
            }
        } catch (ServletException | IOException exception) {
            idempotencyService.release(redisKey);
            throw exception;
        } finally {
            wrappedResponse.copyBodyToResponse();
        }
    }

    private void handleExistingEntry(
            IdempotencyEntry existingEntry,
            String requestHash,
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {
        if (!existingEntry.requestHash().equals(requestHash)) {
            writeErrorResponse(
                    response,
                    request.getRequestURI(),
                    HttpStatus.CONFLICT,
                    "Idempotency-Key cannot be reused for a different create-order request",
                    List.of()
            );
            return;
        }

        if (existingEntry.isCompleted() && existingEntry.httpStatus() != null) {
            response.setStatus(existingEntry.httpStatus());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setHeader("Idempotency-Replayed", "true");
            if (existingEntry.responseBody() != null) {
                response.getWriter().write(existingEntry.responseBody());
            }
            return;
        }

        writeErrorResponse(
                response,
                request.getRequestURI(),
                HttpStatus.CONFLICT,
                "A request with the same Idempotency-Key is already being processed",
                List.of("Retry after the original request completes")
        );
    }

    private void writeErrorResponse(
            HttpServletResponse response,
            String path,
            HttpStatus status,
            String message,
            List<String> details
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        ApiErrorResponse errorResponse = new ApiErrorResponse(
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path,
                details
        );

        objectMapper.writeValue(response.getWriter(), errorResponse);
    }

    private Charset resolveResponseCharset(ContentCachingResponseWrapper response) {
        if (response.getCharacterEncoding() != null) {
            return Charset.forName(response.getCharacterEncoding());
        }
        return StandardCharsets.UTF_8;
    }
}
