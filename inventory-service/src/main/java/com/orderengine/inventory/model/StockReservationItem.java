package com.orderengine.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "stock_reservation_items")
public class StockReservationItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private StockReservation reservation;

    @Column(name = "sku_id", length = 64, nullable = false)
    private String skuId;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    protected StockReservationItem() {
    }

    public StockReservationItem(StockReservation reservation, String skuId, int quantity) {
        this.reservation = reservation;
        this.skuId = skuId;
        this.quantity = quantity;
    }

    public Long getId() {
        return id;
    }

    public String getSkuId() {
        return skuId;
    }

    public int getQuantity() {
        return quantity;
    }
}