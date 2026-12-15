package com.orderengine.payment.repository;

import com.orderengine.payment.model.PaymentProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PaymentProcessedEventRepository extends JpaRepository<PaymentProcessedEvent, UUID> {
}