package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.InventoryRow;
import com.bizflow.bizflow.dto.OptionResponse;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryRepository itemRepo;
    private final InventoryCategoryRepository categoryRepo;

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
}
