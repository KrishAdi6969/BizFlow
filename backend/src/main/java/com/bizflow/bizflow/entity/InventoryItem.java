package com.bizflow.bizflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;

/** Read-only inventory view used by expenses; saving an expense never changes stock. */
@Entity
@Table(name = "inventory")
@Immutable
@Getter
public class InventoryItem {
    @Id
    @Column(name = "item_id")
    private Long id;

    @Column(name = "business_id", nullable = false)
    private Long businessId;

    @Column(name = "item_name", nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;
}
