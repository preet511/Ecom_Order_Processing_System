package com.ecommerce.orderprocessing.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.orderprocessing.entity.Order;
import com.ecommerce.orderprocessing.entity.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @Query("""
            select distinct o
            from customer_order o
            left join fetch o.items
            where (:status is null or o.status = :status)
            order by o.createdAt desc
            """)
    List<Order> findAllByStatusWithItems(@Param("status") OrderStatus status);

    @Query("""
            select distinct o
            from customer_order o
            left join fetch o.items
            where o.id = :orderId
            """)
    Optional<Order> findOrderWithItemsById(@Param("orderId") Long orderId);

    @Query("""
            select o.status
            from customer_order o
            where o.id = :orderId
            """)
    Optional<OrderStatus> findOrderStatusById(@Param("orderId") Long orderId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update customer_order o
            set o.status = :nextStatus,
                o.updatedAt = CURRENT_TIMESTAMP
            where o.id = :orderId
              and o.status = :currentStatus
            """)
    int updateOrderStatus(
            @Param("orderId") Long orderId,
            @Param("currentStatus") OrderStatus currentStatus,
            @Param("nextStatus") OrderStatus nextStatus
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update customer_order o
            set o.status = :nextStatus,
                o.updatedAt = CURRENT_TIMESTAMP
            where o.status = :currentStatus
            """)
    int updateOrdersByCurrentStatus(
            @Param("currentStatus") OrderStatus currentStatus,
            @Param("nextStatus") OrderStatus nextStatus
    );
}
