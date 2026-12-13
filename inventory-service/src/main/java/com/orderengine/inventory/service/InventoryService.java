package com.orderengine.inventory.service;
import com.orderengine.inventory.dto.CreateSkuRequest;
import com.orderengine.inventory.dto.SkuResponse;
import com.orderengine.inventory.model.InventoryItem;
import com.orderengine.inventory.repository.InventoryItemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InventoryService {

    private final InventoryItemRepository repository;

    public InventoryService(InventoryItemRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public SkuResponse createSku(CreateSkuRequest request) {
        if (repository.existsById(request.getSkuId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "SKU already exists: " + request.getSkuId());
        }
        InventoryItem item = new InventoryItem(
                request.getSkuId(),
                request.getTotalQuantity(),
                request.resolvedHoldTtlSeconds()
        );
        return SkuResponse.from(repository.save(item));
    }

    @Transactional(readOnly = true)
    public SkuResponse getSku(String skuId) {
        InventoryItem item = repository.findById(skuId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "SKU not found: " + skuId));
        return SkuResponse.from(item);
    }
    
    @Transactional
    public SkuResponse reserveStockOptimistic(String skuId, int quantity) {
        InventoryItem item = repository.findById(skuId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "SKU not found: " + skuId));
        try {
            item.reserve(quantity);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
        return SkuResponse.from(repository.saveAndFlush(item));
    }
    
    @Transactional
    public SkuResponse reserveStockPessimistic(String skuId, int quantity) {
        InventoryItem item = repository.findBySkuIdForUpdate(skuId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "SKU not found: " + skuId));
        try {
            item.reserve(quantity);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }
        return SkuResponse.from(repository.saveAndFlush(item));
    }
    
}
