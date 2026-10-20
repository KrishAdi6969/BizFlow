package com.bizflow.bizflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "equipment")
@Getter
@Setter
public class Equipment extends BaseEntity {
    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal cost;

    @Column(length = 255)
    private String company;

    // Matches the foreign key from equipment.created_by to users.email.
    @Column(nullable = false, length = 255)
    private String createdBy;
}
