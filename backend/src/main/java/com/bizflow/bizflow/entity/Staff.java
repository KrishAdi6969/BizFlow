package com.bizflow.bizflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.sql.Timestamp;


@Entity
@Table(name = "staffs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Staff extends BaseEntity{

    private String firstName;
    private String lastName;
    private String profilePhoto;
    private Long userId;
    private Long businessLocationId;
    @UpdateTimestamp
    private Timestamp updatedAt;
}
