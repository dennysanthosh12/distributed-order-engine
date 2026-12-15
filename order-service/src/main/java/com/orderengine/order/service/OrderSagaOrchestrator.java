package com.orderengine.order.service;

import com.orderengine.contracts.events.AuthorizePaymentCommand;
import com.orderengine.contracts.events.CommitInventoryCommand;
import com.orderengine.contracts.events.InventoryRejectedEvent;
import com.orderengine.contracts.events.InventoryReservedEvent;
import com.orderengine.contracts.events.KafkaTopics;
import com.orderengine.contracts.events.PaymentAuthorizedEvent;
import com.orderengine.contracts.events.PaymentFailedEvent;
import com.orderengine.contracts.events.ReleaseInventoryCommand;
import com.orderengine.order.model.Order;
import com.orderengine.order.model.OrderProcessedEvent;
import com.orderengine.order.model.OrderStatus;
import com.orderengine.order.repository.OrderProcessedEventRepository;
import com.orderengine.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class OrderSagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(OrderSagaOrchestrator.class);

    private final OrderRepository orderRepository;
    private final OrderProcessedEventRepository processedEventRepository;
    private final OutboxService outboxService;

    public OrderSagaOrchestrator(
            OrderRepository orderRepository,
            OrderProcessedEventRepository processedEventRepository,
            OutboxService outboxService) {
        this.orderRepository = orderRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxService = outboxService;
    }

    @Transactional
    public void onInventoryReserved(UUID eventId, InventoryReservedEvent event) {
        if (processedEventRepository.existsById(eventId)) {
            return;
        }
        processedEventRepository.save(new OrderProcessedEvent(eventId, "InventoryReservedEvent"));

        Order order = orderRepository.findById(event.getOrderId()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING) {
            log.warn("Ignoring InventoryReservedEvent for orderId={} in status={}",
                    event.getOrderId(), order != null ? order.getStatus() : "MISSING");
            return;
        }

        order.setStatus(OrderStatus.INVENTORY_RESERVED);
        order.setReservationId(event.getReservationId());
        orderRepository.save(order);

        AuthorizePaymentCommand cmd = new AuthorizePaymentCommand(
                order.getOrderId(),
                order.getCustomerId(),
                order.getTotalAmountCents(),
                order.getCurrency(),
                order.getPaymentMethodToken() != null ? order.getPaymentMethodToken() : "pm_tok_visa_4242"
        );

        outboxService.enqueue(
                KafkaTopics.ORDER_COMMANDS,
                "ORDER",
                order.getOrderId().toString(),
                "AuthorizePaymentCommand",
                cmd
        );

        log.info("Saga Step 2: Inventory reserved [orderId={}, reservationId={}] -> enqueued AuthorizePaymentCommand",
                order.getOrderId(), event.getReservationId());
    }

    @Transactional
    public void onInventoryRejected(UUID eventId, InventoryRejectedEvent event) {
        if (processedEventRepository.existsById(eventId)) {
            return;
        }
        processedEventRepository.save(new OrderProcessedEvent(eventId, "InventoryRejectedEvent"));

        Order order = orderRepository.findById(event.getOrderId()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING) {
            return;
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setFailureReason(event.getReason());
        orderRepository.save(order);

        log.warn("Saga Aborted: Inventory rejected [orderId={}, reason={}] -> Order CANCELLED",
                order.getOrderId(), event.getReason());
    }

    @Transactional
    public void onPaymentAuthorized(UUID eventId, PaymentAuthorizedEvent event) {
        if (processedEventRepository.existsById(eventId)) {
            return;
        }
        processedEventRepository.save(new OrderProcessedEvent(eventId, "PaymentAuthorizedEvent"));

        Order order = orderRepository.findById(event.getOrderId()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.INVENTORY_RESERVED) {
            log.warn("Ignoring PaymentAuthorizedEvent for orderId={} in status={}",
                    event.getOrderId(), order != null ? order.getStatus() : "MISSING");
            return;
        }

        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentId(event.getPaymentId());
        orderRepository.save(order);

        CommitInventoryCommand commitCmd = new CommitInventoryCommand(
                order.getOrderId(),
                order.getReservationId()
        );

        outboxService.enqueue(
                KafkaTopics.ORDER_COMMANDS,
                "ORDER",
                order.getOrderId().toString(),
                "CommitInventoryCommand",
                commitCmd
        );

        log.info("Saga Completed: Payment authorized [orderId={}, paymentId={}] -> Order CONFIRMED & enqueued CommitInventoryCommand",
                order.getOrderId(), event.getPaymentId());
    }

    @Transactional
    public void onPaymentFailed(UUID eventId, PaymentFailedEvent event) {
        if (processedEventRepository.existsById(eventId)) {
            return;
        }
        processedEventRepository.save(new OrderProcessedEvent(eventId, "PaymentFailedEvent"));

        Order order = orderRepository.findById(event.getOrderId()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.INVENTORY_RESERVED) {
            return;
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setFailureReason(event.getReason());
        orderRepository.save(order);

        ReleaseInventoryCommand releaseCmd = new ReleaseInventoryCommand(
                order.getOrderId(),
                order.getReservationId(),
                event.getReason()
        );

        outboxService.enqueue(
                KafkaTopics.ORDER_COMMANDS,
                "ORDER",
                order.getOrderId().toString(),
                "ReleaseInventoryCommand",
                releaseCmd
        );

        log.warn("Saga Compensating: Payment failed [orderId={}, reason={}] -> Order CANCELLED & enqueued ReleaseInventoryCommand",
                order.getOrderId(), event.getReason());
    }
}