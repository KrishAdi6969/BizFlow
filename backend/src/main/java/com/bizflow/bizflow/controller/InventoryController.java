package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.CategoryRequest;
import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.dto.InventoryItemResponse;
import com.bizflow.bizflow.dto.InventoryRow;
import com.bizflow.bizflow.dto.OptionResponse;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryRepository itemRepo;
    private final InventoryCategoryRepository categoryRepo;
    private final InventoryService inventoryService;

    @GetMapping("/items")
    public List<InventoryRow> items(@RequestParam Long businessId,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "false") boolean lowOnly,
                                        @RequestParam(required = false) Long categoryId) {
        String query = (q == null || q.isBlank()) ? null : q.trim();

        return itemRepo.search(businessId, query, lowOnly, categoryId)
                .stream()
                .map(InventoryRow::from)
                .toList();
    }

    @GetMapping("/categories")
    public List<OptionResponse> categories(@RequestParam Long businessId) {
        return categoryRepo.findByBusinessIdOrderByName(businessId).stream()
                .map(c -> new OptionResponse(c.getId(), c.getName()))
                .toList();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public OptionResponse createCategory(@RequestParam Long businessId, @Valid @RequestBody CategoryRequest req) {
        return inventoryService.createCategory(businessId, req);
    }

    @GetMapping("/items/{id}")
    public InventoryItemResponse getItem(@PathVariable Long id, @RequestParam Long businessId) {
        return inventoryService.get(businessId, id);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryItemResponse createItem(Principal principal, @RequestParam Long businessId,
                                            @Valid @RequestBody InventoryItemRequest req) {
        return inventoryService.create(businessId, principal == null ? null : principal.getName(), req);
    }

    @PutMapping("/items/{id}")
    public InventoryItemResponse updateItem(@PathVariable Long id,
                                            @RequestParam Long businessId,
                                            @Valid @RequestBody InventoryItemRequest req) {
        return inventoryService.update(businessId, id, req);
    }
}
