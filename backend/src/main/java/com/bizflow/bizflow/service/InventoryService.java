package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.dto.InventoryItemResponse;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository itemRepo;
    private final InventoryCategoryRepository categoryRepo;

    @Transactional(readOnly = true)
    public InventoryItemResponse get(Long businessId, Long id) {
        // Fixed: Mapped utilizing InventoryItemResponse rather than ItemResponse
        return InventoryItemResponse.from(find(businessId, id));
    }

    @Transactional
    public InventoryItemResponse create(Long businessId, InventoryItemRequest req) {
        String sku = normalize(req.sku());
        if (sku != null && itemRepo.existsByBusinessIdAndSku(businessId, sku)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SKU already exists");
        }

        Inventory item = new Inventory(); // Fixed: Ensured Entity type matches your naming 'Inventory'
        item.setBusinessId(businessId);
        item.setQuantity(req.quantity() == null ? BigDecimal.ZERO : req.quantity());
        apply(item, req, sku, businessId);

        return InventoryItemResponse.from(itemRepo.save(item));
    }

    @Transactional
    public InventoryItemResponse update(Long businessId, Long id, InventoryItemRequest req) {
        Inventory item = find(businessId, id); // Fixed: Bound to Inventory type
        String sku = normalize(req.sku());
        if (sku != null && itemRepo.existsByBusinessIdAndSkuAndIdNot(businessId, sku, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SKU already exists");
        }
        apply(item, req, sku, businessId);   // quantity is deliberately not changed here
        return InventoryItemResponse.from(item);
    }

    private void apply(Inventory item, InventoryItemRequest req, String sku, Long businessId) {
        InventoryCategory category = categoryRepo.findByIdAndBusinessId(req.categoryId(), businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid category"));
        item.setName(req.name().trim());
        item.setSku(sku);
        item.setDescription(req.description());
        item.setUnit(req.unit().trim());
        item.setMinLevel(req.minLevel());
        item.setCategory(category);
    }

    private Inventory find(Long businessId, Long id) {
        return itemRepo.findByIdAndBusinessId(id, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
    }

    private String normalize(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
