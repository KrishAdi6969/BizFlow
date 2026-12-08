package com.bizflow.bizflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "inventory_categories")
@Getter
@Setter
public class InventoryCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id")
    private Long id;

    @Column(name = "category_name")
    private String name;

    @Column(name = "business_id")
    private Long businessId;

    public static InventoryCategory forBusiness(Long businessId, String name) {
        InventoryCategory category = new InventoryCategory();
        category.businessId = businessId;
        category.name = name;
        return category;
    }
}

