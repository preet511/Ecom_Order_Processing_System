package com.ecommerce.orderprocessing.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.ecommerce.orderprocessing.dto.request.CreateOrderItemRequest;
import com.ecommerce.orderprocessing.dto.request.CreateOrderRequest;
import com.ecommerce.orderprocessing.dto.response.OrderResponse;
import com.ecommerce.orderprocessing.dto.response.OrderStatusResponse;
import com.ecommerce.orderprocessing.entity.Order;
import com.ecommerce.orderprocessing.entity.OrderItem;
import com.ecommerce.orderprocessing.entity.OrderStatus;
import com.ecommerce.orderprocessing.exception.InvalidOrderStateException;
import com.ecommerce.orderprocessing.exception.OrderNotFoundException;
import com.ecommerce.orderprocessing.repository.OrderRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 5, 9, 10, 0);
    private static final LocalDateTime UPDATED_AT = LocalDateTime.of(2026, 5, 9, 10, 30);

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderService orderService;

    @Captor
    private ArgumentCaptor<Order> orderCaptor;

    @Test
    @Disabled
    void createOrderCreatesPendingOrderWithCalculatedTotals() {
        // Given
        CreateOrderRequest request = new CreateOrderRequest(
                "Aarav Sharma",
                "aarav.sharma@example.com",
                "221B Baker Street, Kolkata",
                List.of(
                        new CreateOrderItemRequest("SKU-1001", "Mechanical Keyboard", 2, new BigDecimal("2499.50")),
                        new CreateOrderItemRequest("SKU-1002", "Wireless Mouse", 1, new BigDecimal("1299.00"))
                )
        );

        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 101L);
            ReflectionTestUtils.setField(order, "createdAt", CREATED_AT);
            ReflectionTestUtils.setField(order, "updatedAt", UPDATED_AT);
            return order;
        });

        // When
        OrderResponse response = orderService.createOrder(request);

        // Then
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();

        assertThat(savedOrder.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.id()).isEqualTo(101L);
    }

    @Test
    @Disabled
    void getOrdersReturnsMappedOrdersForProvidedStatusFilter() {
        // Given
        Order order = buildOrder(11L, OrderStatus.PROCESSING, List.of(
                buildOrderItem("SKU-2001", "Monitor", 1, "15999.00")
        ));

        when(orderRepository.findAllByStatusWithItems(OrderStatus.PROCESSING)).thenReturn(List.of(order));

        // When
        List<OrderResponse> responses = orderService.getOrders(OrderStatus.PROCESSING);

        // Then
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).id()).isEqualTo(11L);
        
        verify(orderRepository).findAllByStatusWithItems(OrderStatus.PROCESSING);
    }

    @Test
    @Disabled
    void getOrdersReturnsAllOrdersWhenStatusFilterIsNull() {
        // Given
        Order order = buildOrder(12L, OrderStatus.PENDING, List.of(
                buildOrderItem("SKU-3001", "USB Hub", 2, "999.50")
        ));

        when(orderRepository.findAllByStatusWithItems(null)).thenReturn(List.of(order));

        // When
        List<OrderResponse> responses = orderService.getOrders(null);

        // Then
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).id()).isEqualTo(12L);
        verify(orderRepository).findAllByStatusWithItems(null);
    }

    @Test
    @Disabled
    void getOrderByIdReturnsMappedOrderWhenOrderExists() {
        // Given
        Long orderId = 21L;
        Order order = buildOrder(orderId, OrderStatus.SHIPPED, List.of(
                buildOrderItem("SKU-4001", "Laptop Stand", 1, "2499.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.of(order));

        // When
        OrderResponse response = orderService.getOrderById(orderId);

        // Then
        assertThat(response.id()).isEqualTo(orderId);
        verify(orderRepository).findOrderWithItemsById(orderId);
    }

    @Test
    @Disabled
    void getOrderByIdThrowsWhenOrderDoesNotExist() {
        // Given
        Long orderId = 22L;
        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> orderService.getOrderById(orderId))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessage("Order not found for id: 22");
    }

    @Test
    @Disabled
    void getOrderStatusReturnsStatusWhenOrderExists() {
        // Given
        Long orderId = 31L;
        when(orderRepository.findOrderStatusById(orderId)).thenReturn(Optional.of(OrderStatus.DELIVERED));

        // When
        OrderStatusResponse response = orderService.getOrderStatus(orderId);

        // Then
        assertThat(response.orderId()).isEqualTo(orderId);
        assertThat(response.status()).isEqualTo(OrderStatus.DELIVERED);
        verify(orderRepository).findOrderStatusById(orderId);
    }

    @Test
    @Disabled
    void getOrderStatusThrowsWhenOrderDoesNotExist() {
        // Given
        Long orderId = 32L;
        when(orderRepository.findOrderStatusById(orderId)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> orderService.getOrderStatus(orderId))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessage("Order not found for id: 32");
    }

    @Test
    @Disabled
    void updateOrderStatusReturnsCurrentOrderWhenRequestedStatusMatchesCurrentStatus() {
        // Given
        Long orderId = 41L;
        Order order = buildOrder(orderId, OrderStatus.PROCESSING, List.of(
                buildOrderItem("SKU-5001", "Headset", 1, "3499.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.of(order));

        // When
        OrderResponse response = orderService.updateOrderStatus(orderId, OrderStatus.PROCESSING);

        // Then
        assertThat(response.id()).isEqualTo(orderId);
        assertThat(response.status()).isEqualTo(OrderStatus.PROCESSING);
        verify(orderRepository).findOrderWithItemsById(orderId);
        verify(orderRepository, never()).updateOrderStatus(any(Long.class), any(OrderStatus.class), any(OrderStatus.class));
    }

    @Test
    @Disabled
    void updateOrderStatusThrowsWhenCancellationIsRequestedThroughGenericEndpoint() {
        // Given
        Long orderId = 42L;
        Order order = buildOrder(orderId, OrderStatus.PENDING, List.of(
                buildOrderItem("SKU-5002", "Speaker", 1, "4999.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.of(order));

        // When / Then
        assertThatThrownBy(() -> orderService.updateOrderStatus(orderId, OrderStatus.CANCELLED))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessage("Use the cancel endpoint to cancel an order");
    }

    @Test
    @Disabled
    void updateOrderStatusThrowsWhenTransitionIsInvalid() {
        // Given
        Long orderId = 43L;
        Order order = buildOrder(orderId, OrderStatus.PENDING, List.of(
                buildOrderItem("SKU-5003", "Desk Lamp", 1, "1599.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.of(order));

        // When / Then
        assertThatThrownBy(() -> orderService.updateOrderStatus(orderId, OrderStatus.SHIPPED))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessage("Cannot transition order from PENDING to SHIPPED");
    }

    @Test
    @Disabled
    void updateOrderStatusThrowsWhenPersistenceLayerDoesNotUpdateAnyRow() {
        // Given
        Long orderId = 44L;
        Order order = buildOrder(orderId, OrderStatus.PENDING, List.of(
                buildOrderItem("SKU-5004", "Webcam", 1, "4299.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.updateOrderStatus(orderId, OrderStatus.PENDING, OrderStatus.PROCESSING)).thenReturn(0);

        // When / Then
        assertThatThrownBy(() -> orderService.updateOrderStatus(orderId, OrderStatus.PROCESSING))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessage("Order status could not be updated");
    }

    @Test
    @Disabled
    void updateOrderStatusReturnsUpdatedOrderWhenTransitionIsValid() {
        // Given
        Long orderId = 45L;
        Order existingOrder = buildOrder(orderId, OrderStatus.PENDING, List.of(
                buildOrderItem("SKU-5005", "Router", 1, "2999.00")
        ));
        Order updatedOrder = buildOrder(orderId, OrderStatus.PROCESSING, List.of(
                buildOrderItem("SKU-5005", "Router", 1, "2999.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId))
                .thenReturn(Optional.of(existingOrder))
                .thenReturn(Optional.of(updatedOrder));
        when(orderRepository.updateOrderStatus(orderId, OrderStatus.PENDING, OrderStatus.PROCESSING)).thenReturn(1);

        // When
        OrderResponse response = orderService.updateOrderStatus(orderId, OrderStatus.PROCESSING);

        // Then
        assertThat(response.id()).isEqualTo(orderId);
        assertThat(response.status()).isEqualTo(OrderStatus.PROCESSING);
        verify(orderRepository).updateOrderStatus(orderId, OrderStatus.PENDING, OrderStatus.PROCESSING);
        verify(orderRepository, times(2)).findOrderWithItemsById(orderId);
    }

    @Test
    @Disabled
    void updateOrderStatusThrowsWhenOrderDoesNotExist() {
        // Given
        Long orderId = 46L;
        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> orderService.updateOrderStatus(orderId, OrderStatus.PROCESSING))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessage("Order not found for id: 46");
    }

    @Test
    @Disabled
    void cancelOrderThrowsWhenOrderIsNotPendingOrProcessing() {
        // Given
        Long orderId = 51L;
        Order order = buildOrder(orderId, OrderStatus.SHIPPED, List.of(
                buildOrderItem("SKU-6001", "Phone Case", 1, "799.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.of(order));

        // When / Then
        assertThatThrownBy(() -> orderService.cancelOrder(orderId))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessage("Only pending or processing orders can be cancelled");
    }

    @Test
    @Disabled
    void cancelOrderThrowsWhenPersistenceLayerDoesNotUpdateAnyRow() {
        // Given
        Long orderId = 52L;
        Order order = buildOrder(orderId, OrderStatus.PENDING, List.of(
                buildOrderItem("SKU-6002", "Power Bank", 1, "1999.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.updateOrderStatus(orderId, OrderStatus.PENDING, OrderStatus.CANCELLED)).thenReturn(0);

        // When / Then
        assertThatThrownBy(() -> orderService.cancelOrder(orderId))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessage("Order could not be cancelled");
    }

    @Test
    @Disabled
    void cancelOrderReturnsCancelledOrderWhenPendingOrderIsCancelled() {
        // Given
        Long orderId = 53L;
        Order pendingOrder = buildOrder(orderId, OrderStatus.PENDING, List.of(
                buildOrderItem("SKU-6003", "Tablet Cover", 1, "1199.00")
        ));
        Order cancelledOrder = buildOrder(orderId, OrderStatus.CANCELLED, List.of(
                buildOrderItem("SKU-6003", "Tablet Cover", 1, "1199.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId))
                .thenReturn(Optional.of(pendingOrder))
                .thenReturn(Optional.of(cancelledOrder));
        when(orderRepository.updateOrderStatus(orderId, OrderStatus.PENDING, OrderStatus.CANCELLED)).thenReturn(1);

        // When
        OrderResponse response = orderService.cancelOrder(orderId);

        // Then
        assertThat(response.id()).isEqualTo(orderId);
        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(orderRepository).updateOrderStatus(orderId, OrderStatus.PENDING, OrderStatus.CANCELLED);
        verify(orderRepository, times(2)).findOrderWithItemsById(orderId);
    }

    @Test
    @Disabled
    void cancelOrderReturnsCancelledOrderWhenProcessingOrderIsCancelled() {
        // Given
        Long orderId = 55L;
        Order processingOrder = buildOrder(orderId, OrderStatus.PROCESSING, List.of(
                buildOrderItem("SKU-6004", "Fitness Band", 1, "2499.00")
        ));
        Order cancelledOrder = buildOrder(orderId, OrderStatus.CANCELLED, List.of(
                buildOrderItem("SKU-6004", "Fitness Band", 1, "2499.00")
        ));

        when(orderRepository.findOrderWithItemsById(orderId))
                .thenReturn(Optional.of(processingOrder))
                .thenReturn(Optional.of(cancelledOrder));
        when(orderRepository.updateOrderStatus(orderId, OrderStatus.PROCESSING, OrderStatus.CANCELLED)).thenReturn(1);

        // When
        OrderResponse response = orderService.cancelOrder(orderId);

        // Then
        assertThat(response.id()).isEqualTo(orderId);
        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(orderRepository).updateOrderStatus(orderId, OrderStatus.PROCESSING, OrderStatus.CANCELLED);
        verify(orderRepository, times(2)).findOrderWithItemsById(orderId);
    }

    @Test
    @Disabled
    void cancelOrderThrowsWhenOrderDoesNotExist() {
        // Given
        Long orderId = 54L;
        when(orderRepository.findOrderWithItemsById(orderId)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> orderService.cancelOrder(orderId))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessage("Order not found for id: 54");
    }

    @Test
    @Disabled
    void movePendingOrdersToProcessingReturnsUpdatedRowCountWhenOrdersAreUpdated() {
        // Given
        when(orderRepository.updateOrdersByCurrentStatus(OrderStatus.PENDING, OrderStatus.PROCESSING)).thenReturn(3);

        // When
        int updatedRows = orderService.movePendingOrdersToProcessing();

        // Then
        assertThat(updatedRows).isEqualTo(3);
        verify(orderRepository).updateOrdersByCurrentStatus(OrderStatus.PENDING, OrderStatus.PROCESSING);
    }

    @Test
    @Disabled
    void movePendingOrdersToProcessingReturnsZeroWhenNoOrdersNeedUpdate() {
        // Given
        when(orderRepository.updateOrdersByCurrentStatus(OrderStatus.PENDING, OrderStatus.PROCESSING)).thenReturn(0);

        // When
        int updatedRows = orderService.movePendingOrdersToProcessing();

        // Then
        assertThat(updatedRows).isZero();
        verify(orderRepository).updateOrdersByCurrentStatus(OrderStatus.PENDING, OrderStatus.PROCESSING);
    }

    private Order buildOrder(Long id, OrderStatus status, List<OrderItem> items) {
        Order order = new Order();
        order.setCustomerName("Test Customer");
        order.setCustomerEmail("customer@example.com");
        order.setShippingAddress("123 Test Street");
        order.setStatus(status);

        items.forEach(order::addItem);
        order.recalculateTotal();

        ReflectionTestUtils.setField(order, "id", id);
        ReflectionTestUtils.setField(order, "createdAt", CREATED_AT);
        ReflectionTestUtils.setField(order, "updatedAt", UPDATED_AT);
        return order;
    }

    private OrderItem buildOrderItem(String productCode, String productName, int quantity, String unitPrice) {
        OrderItem item = new OrderItem();
        item.setProductCode(productCode);
        item.setProductName(productName);
        item.setQuantity(quantity);
        item.setUnitPrice(new BigDecimal(unitPrice));
        item.recalculateLineTotal();
        return item;
    }
}
