package com.orderengine.order.repository;

import com.orderengine.order.model.OrderProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderProcessedEventRepository extends JpaRepository<OrderProcessedEvent, UUID> {
}