package com.ecommerce.orderprocessing.scheduler;

import com.ecommerce.orderprocessing.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderStatusScheduler {

    @Autowired
    private OrderService orderService;

    @Scheduled(cron = "${order.processing.pending-to-processing-cron}")
    public void movePendingOrdersToProcessing() {
        orderService.movePendingOrdersToProcessing();
    }
}
