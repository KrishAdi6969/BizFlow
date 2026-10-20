package com.bizflow.bizflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.sql.Timestamp;


@Entity
@Table(name = "business_locations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessLocation extends BaseEntity {

    private String streetNumber;
    private String street;
    private String city;
    private String province;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Boolean isHeadOffice;

    @UpdateTimestamp
    private Timestamp updatedAt;
}
