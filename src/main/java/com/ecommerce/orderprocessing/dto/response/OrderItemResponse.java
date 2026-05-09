package com.ecommerce.orderprocessing.dto.response;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

public record OrderItemResponse(
        @Schema(description = "Unique product code", example = "SKU-1001")
        String productCode,

        @Schema(description = "Product display name", example = "Mechanical Keyboard")
        String productName,

        @Schema(description = "Number of units ordered", example = "2")
        Integer quantity,

        @Schema(description = "Price of a single unit", example = "2499.50")
        BigDecimal unitPrice,
        
        @Schema(description = "Total price for this line item", example = "4999.00")
        BigDecimal lineTotal
) {
}
