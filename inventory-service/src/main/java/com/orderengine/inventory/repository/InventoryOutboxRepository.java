package com.orderengine.inventory.repository;
import com.orderengine.inventory.model.InventoryOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface InventoryOutboxRepository extends JpaRepository<InventoryOutboxEvent, UUID> {
}