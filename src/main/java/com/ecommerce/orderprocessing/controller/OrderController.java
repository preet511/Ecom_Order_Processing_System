package com.ecommerce.orderprocessing.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.orderprocessing.dto.request.CreateOrderRequest;
import com.ecommerce.orderprocessing.dto.request.UpdateOrderStatusRequest;
import com.ecommerce.orderprocessing.dto.response.OrderResponse;
import com.ecommerce.orderprocessing.dto.response.OrderStatusResponse;
import com.ecommerce.orderprocessing.entity.OrderStatus;
import com.ecommerce.orderprocessing.service.OrderService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(
        name = "Order Management",
        description = "APIs for creating orders, checking order details, updating order status, and cancelling pending or processing orders."
)
public class OrderController {

    @Autowired
    private OrderService orderService;

    @PostMapping
    @Operation(
            summary = "Create a new order",
            description = "Creates a customer order with one or more items. The created order starts in PENDING status. "
                    + "Provide an Idempotency-Key header to avoid duplicate order creation on retries."
    )
    public ResponseEntity<OrderResponse> createOrder(
        @Valid @RequestBody CreateOrderRequest request
    ) {
        OrderResponse response = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    @GetMapping
    @Operation(
            summary = "List orders",
            description = "Returns all orders. You can optionally filter by order status."
    )
    public ResponseEntity<List<OrderResponse>> getOrders(
            @RequestParam(required = false) OrderStatus status
    ) {
        return ResponseEntity.ok(orderService.getOrders(status));
    }


    @GetMapping("/{orderId}")
    @Operation(
            summary = "Get order by ID",
            description = "Fetches a single order with its item details."
    )
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(orderService.getOrderById(orderId));
    }


    @GetMapping("/{orderId}/status")
    @Operation(
            summary = "Get order status",
            description = "Returns only the current status of a specific order."
    )
    public ResponseEntity<OrderStatusResponse> getOrderStatus(
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(orderService.getOrderStatus(orderId));
    }


    @PatchMapping("/{orderId}/status")
    @Operation(
            summary = "Update order status",
            description = "Allowed status flow is PENDING to PROCESSING to SHIPPED to DELIVERED."
    )
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request
    ) {
        return ResponseEntity.ok(orderService.updateOrderStatus(orderId, request.status()));
    }
    

    @PostMapping("/{orderId}/cancel")
    @Operation(
            summary = "Cancel an order",
            description = "Cancels an order only if its current status is PENDING or PROCESSING."
    )
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(orderService.cancelOrder(orderId));
    }
}
