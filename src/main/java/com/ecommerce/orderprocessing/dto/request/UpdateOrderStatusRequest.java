package com.ecommerce.orderprocessing.dto.request;

import com.ecommerce.orderprocessing.entity.OrderStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(
        @Schema(
                description = "New status to apply to the order",
                example = "SHIPPED",
                allowableValues = {"PENDING", "PROCESSING", "SHIPPED", "DELIVERED"}
        )
        @NotNull(message = "Status is required")
        OrderStatus status
) {
}
