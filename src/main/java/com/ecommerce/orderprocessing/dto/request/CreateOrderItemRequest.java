package com.ecommerce.orderprocessing.dto.request;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrderItemRequest(
        @Schema(description = "Unique product code", example = "SKU-1001")
        @NotBlank(message = "Product code is required")
        @Size(max = 50, message = "Product code must be at most 50 characters")
        String productCode,

        @Schema(description = "Product display name", example = "Mechanical Keyboard")
        @NotBlank(message = "Product name is required")
        @Size(max = 180, message = "Product name must be at most 180 characters")
        String productName,

        @Schema(description = "Number of units ordered", example = "2")
        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        Integer quantity,
        
        @Schema(description = "Price of a single unit", example = "2499.50")
        @NotNull(message = "Unit price is required")
        @DecimalMin(value = "0.01", message = "Unit price must be greater than 0")
        @Digits(integer = 10, fraction = 2, message = "Unit price must have up to 10 digits and 2 decimal places")
        BigDecimal unitPrice
) {
}
