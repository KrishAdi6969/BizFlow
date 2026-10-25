package com.bizflow.bizflow.entity;

import com.bizflow.bizflow.enums.StockTransactionType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A single stock movement for an inventory item, kept as an audit trail of quantity changes. */
@Entity
@Table(name = "inventory_transactions")
@Getter
@Setter
public class StockTransaction extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id")
    private Inventory item;

    private Long userId;

    @Enumerated(EnumType.STRING)
    private StockTransactionType type;

    private BigDecimal quantityChange;

    private BigDecimal quantityBefore;

    private BigDecimal quantityAfter;

    private String supplier;

    private BigDecimal unitCost;

    private String reason;

    private String note;

    private LocalDate transactionDate;
}
