package com.orderengine.inventory.scheduler;

import com.orderengine.inventory.model.InventoryItem;
import com.orderengine.inventory.model.StockReservation;
import com.orderengine.inventory.model.StockReservationItem;
import com.orderengine.inventory.repository.InventoryItemRepository;
import com.orderengine.inventory.repository.StockReservationRepository;
import com.orderengine.inventory.service.RedisStockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Component
public class ReservationExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryScheduler.class);

    private final StockReservationRepository reservationRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final RedisStockService redisStockService;

    public ReservationExpiryScheduler(
            StockReservationRepository reservationRepository,
            InventoryItemRepository inventoryItemRepository,
            RedisStockService redisStockService) {
        this.reservationRepository = reservationRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.redisStockService = redisStockService;
    }

    @Scheduled(fixedDelay = 30_000L)
    @Transactional
    public void expireStaleReservations() {
        List<StockReservation> expired =
                reservationRepository.findTop50ByStatusAndExpiresAtBefore("RESERVED", Instant.now());

        if (expired.isEmpty()) {
            return;
        }

        for (StockReservation reservation : expired) {
            for (StockReservationItem resItem : reservation.getItems()) {
                InventoryItem item = inventoryItemRepository.findByIdForUpdate(resItem.getSkuId()).orElse(null);
                if (item != null) {
                    item.setReservedQuantity(Math.max(0, item.getReservedQuantity() - resItem.getQuantity()));
                    item.setAvailableQuantity(item.getAvailableQuantity() + resItem.getQuantity());
                    inventoryItemRepository.save(item);
                    redisStockService.syncAvailableStock(item.getSkuId(), item.getAvailableQuantity());
                }
            }
            reservation.setStatus("EXPIRED");
            reservationRepository.save(reservation);
            log.info("Expired stale reservation [reservationId={}, orderId={}]",
                    reservation.getReservationId(), reservation.getOrderId());
        }
    }
}
