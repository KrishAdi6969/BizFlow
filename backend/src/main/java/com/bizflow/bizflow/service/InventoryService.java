package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.CategoryRequest;
import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.dto.OptionResponse;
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
    private final StockService stockService;
    private final InventoryAlertNotifier alertNotifier;

    @Transactional(readOnly = true)
    public InventoryItemResponse get(Long businessId, Long id) {
        // Fixed: Mapped utilizing InventoryItemResponse rather than ItemResponse
        return InventoryItemResponse.from(find(businessId, id));
    }

    @Transactional
    public InventoryItemResponse create(Long businessId, String email, InventoryItemRequest req) {
        String sku = skuOf(req);
        if (itemRepo.existsByBusinessIdAndNameIgnoreCaseAndSkuAndUnitIgnoreCase(
                businessId, req.name().trim(), sku, req.unit().trim())) {
            throw duplicate();
        }

        Inventory item = new Inventory(); // Fixed: Ensured Entity type matches your naming 'Inventory'
        item.setBusinessId(businessId);
        item.setQuantity(req.quantity() == null ? BigDecimal.ZERO : req.quantity());
        apply(item, req, sku, businessId);

        Inventory saved = itemRepo.save(item);
        // The item's history starts here, with its opening stock
        stockService.recordNewItem(email, saved);
        alertNotifier.notifyOnItemCreated(saved);
        return InventoryItemResponse.from(saved);
    }

    @Transactional
    public InventoryItemResponse update(Long businessId, Long id, InventoryItemRequest req) {
        Inventory item = find(businessId, id); // Fixed: Bound to Inventory type
        String sku = skuOf(req);
        if (itemRepo.existsByBusinessIdAndNameIgnoreCaseAndSkuAndUnitIgnoreCaseAndIdNot(
                businessId, req.name().trim(), sku, req.unit().trim(), id)) {
            throw duplicate();
        }
        BigDecimal previousMinLevel = item.getMinLevel();
        apply(item, req, sku, businessId);   // quantity is deliberately not changed here
        alertNotifier.notifyOnMinLevelChanged(item, previousMinLevel);
        return InventoryItemResponse.from(item);
    }

    /** Adds a category to the business. A name already used by the business (any letter case) is a conflict. */
    @Transactional
    public OptionResponse createCategory(Long businessId, CategoryRequest req) {
        String name = req.name().trim();
        if (categoryRepo.existsByBusinessIdAndNameIgnoreCase(businessId, name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A category with this name already exists");
        }
        InventoryCategory category = new InventoryCategory();
        category.setBusinessId(businessId);
        category.setName(name);
        InventoryCategory saved = categoryRepo.save(category);
        return new OptionResponse(saved.getId(), saved.getName());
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

    // Plain form so equal pack sizes compare equal: 1.500 -> "1.5", 2.0 -> "2", 500 -> "500"
    private String skuOf(InventoryItemRequest req) {
        return req.sku().stripTrailingZeros().toPlainString();
    }

    private ResponseStatusException duplicate() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "An item with this name, SKU and unit already exists");
    }
}
