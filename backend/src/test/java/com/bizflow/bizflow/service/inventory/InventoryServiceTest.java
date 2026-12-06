package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.CategoryRequest;
import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.dto.OptionResponse;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** SKU is the pack size (a number, e.g. 1 for a 1 kg bag), unit is what it is measured in, quantity is how many packs. */
@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {
    private static final String EMAIL = "manager@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final long CATEGORY_ID = 3L;

    @Mock InventoryRepository itemRepo;
    @Mock InventoryCategoryRepository categoryRepo;
    @Mock StockService stockService;
    @Mock InventoryAlertNotifier alertNotifier;
    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(itemRepo, categoryRepo, stockService, alertNotifier);
    }

    @Test
    void theSameSkuCanBeUsedByDifferentItems() {
        givenCategory();
        when(itemRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(BUSINESS_ID, EMAIL, request("Rice", "1", "kg", "10"));
        service.create(BUSINESS_ID, EMAIL, request("Beans", "1", "kg", "10"));

        verify(itemRepo, times(2)).save(any());
    }

    @Test
    void theSameItemCanComeInDifferentPackSizes() {
        givenCategory();
        when(itemRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var oneKg = service.create(BUSINESS_ID, EMAIL, request("Rice", "1", "kg", "10"));
        var twoKg = service.create(BUSINESS_ID, EMAIL, request("Rice", "2", "kg", "20"));

        assertThat(oneKg.sku()).isEqualTo("1");
        assertThat(oneKg.quantity()).isEqualByComparingTo("10");
        assertThat(twoKg.sku()).isEqualTo("2");
        assertThat(twoKg.quantity()).isEqualByComparingTo("20");
    }

    @Test
    void skuIsStoredAsAPlainNumberSoEqualPackSizesMatch() {
        givenCategory();
        when(itemRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.create(BUSINESS_ID, EMAIL, request("Rice", "1.500", "kg", "1")).sku()).isEqualTo("1.5");
        assertThat(service.create(BUSINESS_ID, EMAIL, request("Oil", "2.0", "L", "1")).sku()).isEqualTo("2");
        assertThat(service.create(BUSINESS_ID, EMAIL, request("Paste", "500", "g", "1")).sku()).isEqualTo("500");
    }

    @Test
    void addingAnItemThatAlreadyExistsWithTheSameSkuAndUnitIsAConflict() {
        when(itemRepo.existsMatchingIdentity(BUSINESS_ID, new InventoryRepository.ItemIdentity("Rice", "1", "kg"), null))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(BUSINESS_ID, EMAIL, request(" Rice ", "1.0", "kg", "10")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(itemRepo, never()).save(any());
        verifyNoInteractions(stockService);
    }

    @Test
    void editingAnItemIntoAnotherItemsNameSkuAndUnitIsAConflict() {
        when(itemRepo.findByIdAndBusinessId(5L, BUSINESS_ID)).thenReturn(Optional.of(existing("Rice", "2", "kg", "4")));
        when(itemRepo.existsMatchingIdentity(BUSINESS_ID, new InventoryRepository.ItemIdentity("Rice", "1", "kg"), 5L))
                .thenReturn(true);

        assertThatThrownBy(() -> service.update(BUSINESS_ID, 5L, request("Rice", "1", "kg", null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void editingChangesSkuAndUnitButNeverTheQuantity() {
        givenCategory();
        Inventory rice = existing("Rice", "2", "kg", "4");
        when(itemRepo.findByIdAndBusinessId(5L, BUSINESS_ID)).thenReturn(Optional.of(rice));

        var response = service.update(BUSINESS_ID, 5L, request("Rice", "5", "kg", "99"));

        assertThat(response.sku()).isEqualTo("5");
        assertThat(rice.getQuantity()).isEqualByComparingTo("4");
    }

    @Test
    void openingQuantityDefaultsToZero() {
        givenCategory();
        when(itemRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(BUSINESS_ID, EMAIL, request("Rice", "1", "kg", null));

        ArgumentCaptor<Inventory> captor = ArgumentCaptor.forClass(Inventory.class);
        verify(itemRepo).save(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualByComparingTo("0");
    }

    @Test
    void addingAnItemStartsItsHistoryWithTheOpeningStock() {
        givenCategory();
        when(itemRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(BUSINESS_ID, EMAIL, request("Rice", "1", "kg", "10"));

        ArgumentCaptor<Inventory> captor = ArgumentCaptor.forClass(Inventory.class);
        verify(stockService).recordNewItem(eq(EMAIL), captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Rice");
        assertThat(captor.getValue().getQuantity()).isEqualByComparingTo("10");
    }

    @Test
    void editingAnItemDoesNotAddToItsHistory() {
        givenCategory();
        when(itemRepo.findByIdAndBusinessId(5L, BUSINESS_ID)).thenReturn(Optional.of(existing("Rice", "2", "kg", "4")));

        service.update(BUSINESS_ID, 5L, request("Rice", "5", "kg", null));

        verifyNoInteractions(stockService);
    }

    @Test
    void addingACategorySavesTheTrimmedNameForTheBusiness() {
        when(categoryRepo.existsByBusinessIdAndNameIgnoreCase(BUSINESS_ID, "Dry goods")).thenReturn(false);
        when(categoryRepo.save(any())).thenAnswer(invocation -> {
            InventoryCategory saved = invocation.getArgument(0);
            saved.setId(CATEGORY_ID);
            return saved;
        });

        OptionResponse response = service.createCategory(BUSINESS_ID, new CategoryRequest("  Dry goods "));

        ArgumentCaptor<InventoryCategory> saved = ArgumentCaptor.forClass(InventoryCategory.class);
        verify(categoryRepo).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Dry goods");
        assertThat(saved.getValue().getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(response).isEqualTo(new OptionResponse(CATEGORY_ID, "Dry goods"));
    }

    @Test
    void addingACategoryNameTheBusinessAlreadyUsesIsAConflict() {
        when(categoryRepo.existsByBusinessIdAndNameIgnoreCase(BUSINESS_ID, "dry GOODS")).thenReturn(true);

        assertThatThrownBy(() -> service.createCategory(BUSINESS_ID, new CategoryRequest("dry GOODS")))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getReason()).isEqualTo("A category with this name already exists");
                });
        verify(categoryRepo, never()).save(any());
    }

    private void givenCategory() {
        InventoryCategory category = new InventoryCategory();
        category.setId(CATEGORY_ID);
        category.setName("Grains");
        when(categoryRepo.findByIdAndBusinessId(CATEGORY_ID, BUSINESS_ID)).thenReturn(Optional.of(category));
    }

    private InventoryItemRequest request(String name, String sku, String unit, String quantity) {
        return new InventoryItemRequest(name, new BigDecimal(sku), CATEGORY_ID, unit,
                quantity == null ? null : new BigDecimal(quantity), new BigDecimal("2"), null);
    }

    private Inventory existing(String name, String sku, String unit, String quantity) {
        Inventory item = new Inventory();
        item.setId(5L);
        item.setBusinessId(BUSINESS_ID);
        item.setName(name);
        item.setSku(sku);
        item.setUnit(unit);
        item.setQuantity(new BigDecimal(quantity));
        item.setMinLevel(BigDecimal.ONE);
        return item;
    }
}
