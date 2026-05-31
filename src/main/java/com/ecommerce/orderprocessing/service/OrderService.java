package com.ecommerce.orderprocessing.service;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.orderprocessing.config.RedisConfig;
import com.ecommerce.orderprocessing.dto.request.CreateOrderItemRequest;
import com.ecommerce.orderprocessing.dto.request.CreateOrderRequest;
import com.ecommerce.orderprocessing.dto.response.OrderItemResponse;
import com.ecommerce.orderprocessing.dto.response.OrderResponse;
import com.ecommerce.orderprocessing.dto.response.OrderStatusResponse;
import com.ecommerce.orderprocessing.entity.Order;
import com.ecommerce.orderprocessing.entity.OrderItem;
import com.ecommerce.orderprocessing.entity.OrderStatus;
import com.ecommerce.orderprocessing.exception.InvalidOrderStateException;
import com.ecommerce.orderprocessing.exception.OrderNotFoundException;
import com.ecommerce.orderprocessing.repository.OrderRepository;

@Service
@Transactional
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = buildAllowedTransitions();
    private static final Set<OrderStatus> CANCELLABLE_STATUSES = EnumSet.of(OrderStatus.PENDING, OrderStatus.PROCESSING);

    @Autowired
    private OrderRepository orderRepository;

    public OrderResponse createOrder(CreateOrderRequest request) {
        log.info("Creating order for customerEmail={} with itemCount={}", request.customerEmail(), request.items().size());

        Order order = new Order();
        order.setCustomerName(request.customerName());
        order.setCustomerEmail(request.customerEmail());
        order.setShippingAddress(request.shippingAddress());
        order.setStatus(OrderStatus.PENDING);

        for (CreateOrderItemRequest itemRequest : request.items()) {
            order.addItem(toOrderItem(itemRequest));
        }

        order.recalculateTotal();

        Order savedOrder = orderRepository.save(order);

        log.info("Order created successfully. orderId={}, status={}, totalAmount={}",
                savedOrder.getId(), savedOrder.getStatus(), savedOrder.getTotalAmount());
        return mapToResponse(savedOrder);
    }


    private OrderItem toOrderItem(CreateOrderItemRequest itemRequest) {
        OrderItem item = new OrderItem();
        item.setProductCode(itemRequest.productCode());
        item.setProductName(itemRequest.productName());
        item.setQuantity(itemRequest.quantity());
        item.setUnitPrice(itemRequest.unitPrice());
        item.recalculateLineTotal();
        return item;
    }


    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(OrderStatus status) {
        log.info("Fetching orders with statusFilter={}", status != null ? status : "ALL");

        List<OrderResponse> orders = orderRepository.findAllByStatusWithItems(status)
                .stream()
                .map(this::mapToResponse)
                .toList();

        log.info("Fetched {} order(s) for statusFilter={}", orders.size(), status != null ? status : "ALL");
        return orders;
    }


    @Transactional(readOnly = true)
    @Cacheable(cacheNames = RedisConfig.ORDER_BY_ID_CACHE, key = "#orderId")
    public OrderResponse getOrderById(Long orderId) {
        log.info("Fetching order details for orderId={}", orderId);
        return mapToResponse(findOrderWithItems(orderId));
    }


    @Transactional(readOnly = true)
    public OrderStatusResponse getOrderStatus(Long orderId) {
        log.info("Fetching order status for orderId={}", orderId);
        OrderStatus status = orderRepository.findOrderStatusById(orderId)
                .orElseThrow(() -> {
                    log.warn("Order status lookup failed. orderId={} not found", orderId);
                    return new OrderNotFoundException(orderId);
                });
        return new OrderStatusResponse(orderId, status);
    }


    @CacheEvict(cacheNames = RedisConfig.ORDER_BY_ID_CACHE, key = "#orderId")
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus nextStatus) {
        Order order = findOrderWithItems(orderId);
        log.info("Updating order status. orderId={}, currentStatus={}, requestedStatus={}",
                orderId, order.getStatus(), nextStatus);

        if (nextStatus == OrderStatus.CANCELLED) {
            log.warn("Order cancellation attempted through generic status endpoint. orderId={}", orderId);
            throw new InvalidOrderStateException("Use the cancel endpoint to cancel an order");
        }

        if (order.getStatus() == nextStatus) {
            log.info("Order status update skipped because order is already in requested status. orderId={}, status={}",
                    orderId, nextStatus);
            return mapToResponse(order);
        }

        validateTransition(order.getStatus(), nextStatus);

        int updatedRows = orderRepository.updateOrderStatus(orderId, order.getStatus(), nextStatus);
        if (updatedRows == 0) {
            log.warn("Order status update failed at persistence layer. orderId={}, currentStatus={}, requestedStatus={}",
                    orderId, order.getStatus(), nextStatus);
            throw new InvalidOrderStateException("Order status could not be updated");
        }

        log.info("Order status updated successfully. orderId={}, previousStatus={}, newStatus={}",
                orderId, order.getStatus(), nextStatus);
        return mapToResponse(findOrderWithItems(orderId));
    }


    @CacheEvict(cacheNames = RedisConfig.ORDER_BY_ID_CACHE, key = "#orderId")
    public OrderResponse cancelOrder(Long orderId) {
        Order order = findOrderWithItems(orderId);

        if (!CANCELLABLE_STATUSES.contains(order.getStatus())) {
            log.warn("Order cancellation rejected. orderId={}, currentStatus={}", orderId, order.getStatus());
            throw new InvalidOrderStateException("Only pending or processing orders can be cancelled");
        }

        log.info("Cancelling order. orderId={}, currentStatus={}", orderId, order.getStatus());
        int updatedRows = orderRepository.updateOrderStatus(orderId, order.getStatus(), OrderStatus.CANCELLED);
        if (updatedRows == 0) {
            log.warn("Order cancellation failed at persistence layer. orderId={}", orderId);
            throw new InvalidOrderStateException("Order could not be cancelled");
        }

        log.info("Order cancelled successfully. orderId={}", orderId);
        return mapToResponse(findOrderWithItems(orderId));
    }


    @CacheEvict(cacheNames = RedisConfig.ORDER_BY_ID_CACHE, allEntries = true)
    public int movePendingOrdersToProcessing() {
        log.info("Running scheduled order status update for pending orders");
        int updatedRows = orderRepository.updateOrdersByCurrentStatus(
                OrderStatus.PENDING,
                OrderStatus.PROCESSING
        );
        if (updatedRows > 0) {
            log.info("Moved {} pending order(s) to PROCESSING", updatedRows);
        } else {
            log.info("No pending orders found for scheduled status update");
        }
        return updatedRows;
    }


    private Order findOrderWithItems(Long orderId) {
        log.debug("Loading order with items for orderId={}", orderId);
        return orderRepository.findOrderWithItemsById(orderId)
                .orElseThrow(() -> {
                    log.warn("Order lookup failed. orderId={} not found", orderId);
                    return new OrderNotFoundException(orderId);
                });
    }


    private void validateTransition(OrderStatus currentStatus, OrderStatus nextStatus) {
        if (currentStatus == nextStatus) {
            return;
        }

        Set<OrderStatus> allowedStatuses = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowedStatuses.contains(nextStatus)) {
            log.warn("Invalid order status transition attempted. currentStatus={}, requestedStatus={}",
                    currentStatus, nextStatus);
            throw new InvalidOrderStateException(
                    "Cannot transition order from " + currentStatus + " to " + nextStatus
            );
        }
    }


    private OrderResponse mapToResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems()
                .stream()
                .map(item -> new OrderItemResponse(
                        item.getProductCode(),
                        item.getProductName(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getLineTotal()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getShippingAddress(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                itemResponses
        );
    }
    

    private static Map<OrderStatus, Set<OrderStatus>> buildAllowedTransitions() {
        Map<OrderStatus, Set<OrderStatus>> transitions = new EnumMap<>(OrderStatus.class);
        transitions.put(OrderStatus.PENDING, EnumSet.of(OrderStatus.PROCESSING));
        transitions.put(OrderStatus.PROCESSING, EnumSet.of(OrderStatus.SHIPPED));
        transitions.put(OrderStatus.SHIPPED, EnumSet.of(OrderStatus.DELIVERED));
        transitions.put(OrderStatus.DELIVERED, EnumSet.noneOf(OrderStatus.class));
        transitions.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
        return transitions;
    }
}
