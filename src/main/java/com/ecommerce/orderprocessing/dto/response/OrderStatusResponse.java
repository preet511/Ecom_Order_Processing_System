package com.ecommerce.orderprocessing.dto.response;

import com.ecommerce.orderprocessing.entity.OrderStatus;

import io.swagger.v3.oas.annotations.media.Schema;

public record OrderStatusResponse(
        @Schema(description = "Order ID", example = "1")
        Long orderId,
        
        @Schema(description = "Current order status", example = "PROCESSING")
        OrderStatus status
) {
}
