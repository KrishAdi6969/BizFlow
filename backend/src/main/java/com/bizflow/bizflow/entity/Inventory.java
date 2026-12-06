package com.bizflow.bizflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "inventory")
@Getter
@Setter
public class Inventory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Long id;

    @Column(name = "item_name")
    private String name;

    private String description;
    private String sku;
    private String unit;

    @Column(name = "min_level")
    private BigDecimal minLevel;

    @Column(name = "unit_price")
    private BigDecimal unitPrice;

    @Column(name = "business_id")
    private Long businessId;

    @Column(name = "quantity")
    private BigDecimal quantity;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private InventoryCategory category;

    public BigDecimal quantityOrZero() {
        return quantity == null ? BigDecimal.ZERO : quantity;
    }

    public BigDecimal minimumLevelOrZero() {
        return minLevel == null ? BigDecimal.ZERO : minLevel;
    }

    public boolean belowMinimumLevel() {
        return quantityOrZero().compareTo(minimumLevelOrZero()) < 0;
    }
}
