package com.ecommerce.orderprocessing.dto.response;

import java.time.LocalDateTime;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record ApiErrorResponse(
        @Schema(description = "Time when the error occurred in IST", example = "2026-05-09T13:20:00.000")
        LocalDateTime timestamp,

        @Schema(description = "HTTP status code", example = "400")
        int status,

        @Schema(description = "HTTP error reason", example = "Bad Request")
        String error,

        @Schema(description = "Short error message", example = "Validation failed")
        String message,

        @Schema(description = "API path that produced the error", example = "/api/v1/orders/createOrder")
        String path,
        
        @Schema(description = "Detailed validation or business rule errors")
        List<String> details
) {
}
