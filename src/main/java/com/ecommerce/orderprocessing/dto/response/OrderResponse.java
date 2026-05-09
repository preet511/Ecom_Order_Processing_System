package com.ecommerce.orderprocessing.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.ecommerce.orderprocessing.entity.OrderStatus;

import io.swagger.v3.oas.annotations.media.Schema;

public record OrderResponse(
        @Schema(description = "Generated order ID", example = "1")
        Long id,

        @Schema(description = "Customer full name", example = "Aarav Sharma")
        String customerName,

        @Schema(description = "Customer email address", example = "aarav.sharma@example.com")
        String customerEmail,

        @Schema(description = "Shipping address for the order", example = "221B Baker Street, Kolkata")
        String shippingAddress,

        @Schema(description = "Current order status", example = "PENDING")
        OrderStatus status,

        @Schema(description = "Calculated total amount for the order", example = "6298.00")
        BigDecimal totalAmount,

        @Schema(description = "Order creation timestamp in IST", example = "2026-05-09T15:12:12.479")
        LocalDateTime createdAt,

        @Schema(description = "Last order update timestamp in IST", example = "2026-05-09T15:12:12.479")
        LocalDateTime updatedAt,
        
        @Schema(description = "Items included in the order")
        List<OrderItemResponse> items
) {
}
