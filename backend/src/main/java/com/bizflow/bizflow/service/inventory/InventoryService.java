package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.CategoryRequest;
import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.dto.InventoryItemResponse;
import com.bizflow.bizflow.dto.InventoryRow;
import com.bizflow.bizflow.dto.OptionResponse;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository.ItemIdentity;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository itemRepo;
    private final InventoryCategoryRepository categoryRepo;
    private final StockService stockService;
    private final InventoryAlertNotifier alertNotifier;

    @Transactional(readOnly = true)
    public List<InventoryRow> listItems(Long businessId, String search, boolean lowOnly, Long categoryId) {
        String query = search == null || search.isBlank() ? null : search.trim();
        List<Inventory> items = itemRepo.search(businessId, query, lowOnly, categoryId);
        return items.stream()
                .map(InventoryRow::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OptionResponse> listCategories(Long businessId) {
        List<InventoryCategory> categories = categoryRepo.findByBusinessIdOrderByName(businessId);
        return categories.stream()
                .map(category -> new OptionResponse(category.getId(), category.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public InventoryItemResponse get(Long businessId, Long id) {
        return InventoryItemResponse.from(find(businessId, id));
    }

    @Transactional
    public InventoryItemResponse create(Long businessId, String email, InventoryItemRequest req) {
        String sku = skuOf(req);
        var identity = new ItemIdentity(req.name().trim(), sku, req.unit().trim());
        if (itemRepo.existsMatchingIdentity(businessId, identity, null)) {
            throw duplicate();
        }

        Inventory item = new Inventory();
        item.setBusinessId(businessId);
        item.setQuantity(req.quantity() == null ? BigDecimal.ZERO : req.quantity());
        apply(item, req, identity, businessId);

        Inventory saved = itemRepo.save(item);
        // The item's history starts here, with its opening stock
        stockService.recordNewItem(email, saved);
        alertNotifier.notifyOnItemCreated(saved);
        return InventoryItemResponse.from(saved);
    }

    @Transactional
    public InventoryItemResponse update(Long businessId, Long id, InventoryItemRequest req) {
        Inventory item = find(businessId, id);
        String sku = skuOf(req);
        var identity = new ItemIdentity(req.name().trim(), sku, req.unit().trim());
        if (itemRepo.existsMatchingIdentity(businessId, identity, id)) {
            throw duplicate();
        }
        BigDecimal previousMinLevel = item.getMinLevel();
        apply(item, req, identity, businessId);   // quantity is deliberately not changed here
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
        InventoryCategory category = InventoryCategory.forBusiness(businessId, name);
        InventoryCategory saved = categoryRepo.save(category);
        return new OptionResponse(saved.getId(), saved.getName());
    }

    private void apply(Inventory item, InventoryItemRequest req, ItemIdentity identity, Long businessId) {
        var matchingCategory = categoryRepo.findByIdAndBusinessId(req.categoryId(), businessId);
        if (matchingCategory.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid category");
        }
        InventoryCategory category = matchingCategory.get();
        item.setName(identity.name());
        item.setSku(identity.sku());
        item.setDescription(req.description());
        item.setUnit(identity.unit());
        item.setMinLevel(req.minLevel());
        item.setCategory(category);
    }

    private Inventory find(Long businessId, Long id) {
        var matchingItem = itemRepo.findByIdAndBusinessId(id, businessId);
        return matchingItem.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
    }

    // Plain form so equal pack sizes compare equal: 1.500 -> "1.5", 2.0 -> "2", 500 -> "500"
    private String skuOf(InventoryItemRequest req) {
        return req.sku().stripTrailingZeros().toPlainString();
    }

    private ResponseStatusException duplicate() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "An item with this name, SKU and unit already exists");
    }
}
