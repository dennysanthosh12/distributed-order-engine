package com.orderengine.order.controller;

import com.orderengine.contracts.security.SecurityPrincipalUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/orders")
public class AuthCheckController {

    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Map<String, Object> whoAmI() {
        return Map.of(
                "subject", SecurityPrincipalUtils.currentSubject(),
                "role", "ROLE_CUSTOMER",
                "status", "AUTHENTICATED"
        );
    }

    @GetMapping("/customers/{customerId}/access-check")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public Map<String, Object> verifyOwnership(@PathVariable String customerId) {
        SecurityPrincipalUtils.assertOwnerOrAdmin(customerId);
        return Map.of(
                "requestedCustomerId", customerId,
                "authenticatedSubject", SecurityPrincipalUtils.currentSubject(),
                "access", "GRANTED"
        );
    }
}