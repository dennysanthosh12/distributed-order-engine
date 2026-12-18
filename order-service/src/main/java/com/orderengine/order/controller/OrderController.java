package com.orderengine.order.controller;

import com.orderengine.contracts.security.SecurityPrincipalUtils;
import com.orderengine.order.dto.CreateOrderRequest;
import com.orderengine.order.dto.OrderResponse;
import com.orderengine.order.model.IdempotencyRecord;
import com.orderengine.order.service.IdempotencyService;
import com.orderengine.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;
    private final IdempotencyService idempotencyService;

    public OrderController(OrderService orderService, IdempotencyService idempotencyService) {
        this.orderService = orderService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<?> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal Jwt jwt) {

        String principalId = jwt != null ? jwt.getSubject() : SecurityPrincipalUtils.currentSubject();

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String requestHash = idempotencyService.computeRequestHash("POST", "/api/v1/orders", request);
            Optional<IdempotencyRecord> cached =
                    idempotencyService.checkExisting(principalId, idempotencyKey, requestHash);

            if (cached.isPresent()) {
                return ResponseEntity
                        .status(cached.get().getResponseStatus())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(cached.get().getResponseBody());
            }

            OrderResponse created = orderService.createOrder(request);
            idempotencyService.saveRecord(
                    principalId,
                    idempotencyKey,
                    requestHash,
                    HttpStatus.CREATED.value(),
                    created
            );
            URI location = URI.create("/api/v1/orders/" + created.getOrderId());
            return ResponseEntity.created(location).body(created);
        }

        OrderResponse created = orderService.createOrder(request);
        URI location = URI.create("/api/v1/orders/" + created.getOrderId());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<OrderResponse> getOrder(
            @PathVariable UUID orderId) {

        return ResponseEntity.ok(orderService.getOrder(orderId));
    }
}