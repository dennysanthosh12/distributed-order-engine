package com.orderengine.order.service;

import com.orderengine.contracts.events.KafkaTopics;
import com.orderengine.contracts.events.ReserveInventoryCommand;
import com.orderengine.contracts.security.SecurityPrincipalUtils;
import com.orderengine.order.dto.CreateOrderRequest;
import com.orderengine.order.dto.OrderItemDto;
import com.orderengine.order.dto.OrderResponse;
import com.orderengine.order.model.Order;
import com.orderengine.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OutboxService outboxService;

    public OrderService(OrderRepository orderRepository, OutboxService outboxService) {
        this.orderRepository = orderRepository;
        this.outboxService = outboxService;
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
    	String customerId = SecurityPrincipalUtils.currentSubject();
        Order order = new Order(UUID.randomUUID(), customerId, request.getCurrency());

        for (OrderItemDto item : request.getItems()) {
            order.addItem(item.getSkuId(), item.getQuantity(), item.getUnitPriceCents());
        }
        
        String token = (request.getPaymentMethodToken() == null || request.getPaymentMethodToken().isBlank())
                ? "pm_tok_visa_4242"
                : request.getPaymentMethodToken();
        order.setPaymentMethodToken(token);

        Order saved = orderRepository.save(order);

        List<ReserveInventoryCommand.Item> commandItems = saved.getItems().stream()
                .map(i -> new ReserveInventoryCommand.Item(
                        i.getSkuId(),
                        i.getQuantity(),
                        i.getUnitPriceCents()))
                .toList();

        ReserveInventoryCommand command = new ReserveInventoryCommand(
                saved.getOrderId(),
                saved.getCustomerId(),
                saved.getTotalAmountCents(),
                saved.getCurrency(),
                commandItems
        );

        outboxService.enqueue(
                KafkaTopics.ORDER_COMMANDS,
                "ORDER",
                saved.getOrderId().toString(),
                "ReserveInventoryCommand",
                command
        );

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