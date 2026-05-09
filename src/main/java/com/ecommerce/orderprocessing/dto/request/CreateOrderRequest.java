package com.ecommerce.orderprocessing.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
        @Schema(description = "Customer full name", example = "Aarav Sharma")
        @NotBlank(message = "Customer name is required")
        @Size(max = 120, message = "Customer name must be at most 120 characters")
        String customerName,

        @Schema(description = "Customer email address", example = "aarav.sharma@example.com")
        @NotBlank(message = "Customer email is required")
        @Email(message = "Customer email must be valid")
        @Size(max = 180, message = "Customer email must be at most 180 characters")
        String customerEmail,

        @Schema(description = "Shipping address for the order", example = "221B Baker Street, Kolkata")
        @NotBlank(message = "Shipping address is required")
        @Size(max = 500, message = "Shipping address must be at most 500 characters")
        String shippingAddress,

        @Schema(description = "List of items included in the order")
        @NotEmpty(message = "At least one item is required")
        List<@Valid CreateOrderItemRequest> items
) {
}
