package com.orderengine.inventory.controller;
import com.orderengine.inventory.dto.CreateSkuRequest;
import com.orderengine.inventory.dto.SkuResponse;
import com.orderengine.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/skus")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SkuResponse> createSku(@Valid @RequestBody CreateSkuRequest request) {
        SkuResponse created = inventoryService.createSku(request);
        URI location = URI.create("/api/v1/inventory/skus/" + created.getSkuId());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/skus/{skuId}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'SERVICE')")
    public ResponseEntity<SkuResponse> getSku(@PathVariable String skuId) {
        return ResponseEntity.ok(inventoryService.getSku(skuId));
    }
    
    @PostMapping("/skus/{skuId}/reserve-benchmark")
    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE')")
    public ResponseEntity<SkuResponse> reserveBenchmark(
            @PathVariable String skuId,
            @RequestParam(defaultValue = "PESSIMISTIC") String mode,
            @RequestParam(defaultValue = "1") int qty) {

        SkuResponse updated = "OPTIMISTIC".equalsIgnoreCase(mode)
                ? inventoryService.reserveStockOptimistic(skuId, qty)
                : inventoryService.reserveStockPessimistic(skuId, qty);

        return ResponseEntity.ok(updated);
    }
}