package com.orderengine.order.service;

import com.orderengine.order.dto.CreateOrderRequest;
import com.orderengine.order.dto.OrderItemDto;
import com.orderengine.order.dto.OrderResponse;
import com.orderengine.order.model.Order;
import com.orderengine.order.repository.OrderRepository;
import com.orderengine.contracts.security.SecurityPrincipalUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        String customerId = SecurityPrincipalUtils.currentSubject();
        Order order = new Order(UUID.randomUUID(), customerId, request.getCurrency());

        for (OrderItemDto item : request.getItems()) {
            order.addItem(item.getSkuId(), item.getQuantity(), item.getUnitPriceCents());
        }

        Order saved = orderRepository.save(order);
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId) {
        Order order = orderRepository.findWithItemsByOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Order not found: " + orderId));

        SecurityPrincipalUtils.assertOwnerOrAdmin(order.getCustomerId());
        return OrderResponse.from(order);
    }
}