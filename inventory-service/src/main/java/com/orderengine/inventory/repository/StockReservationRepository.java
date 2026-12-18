package com.orderengine.inventory.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.orderengine.inventory.model.StockReservation;

public interface StockReservationRepository extends JpaRepository<StockReservation, String> {
    @EntityGraph(attributePaths = "items")
    Optional<StockReservation> findWithItemsByOrderId(UUID orderId);

    @EntityGraph(attributePaths = "items")
    Optional<StockReservation> findWithItemsByReservationId(String reservationId);

    @EntityGraph(attributePaths = "items")
    List<StockReservation> findTop50ByStatusAndExpiresAtBefore(String status, Instant now);
}
