package com.cloud.computing.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.time.Instant;

@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_products_owner_user_id", columnList = "owner_user_id"),
        @Index(name = "idx_products_sku", columnList = "sku"),
        @Index(name = "idx_products_name", columnList = "name")
})
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private String manufacturer;

    @Column(nullable = false)
    @Min(value = 0, message = "Number of pages must be at least 0")
    @Max(value = 100, message = "Number of pages cannot exceed 100")
    private Integer quantity;

    @Column(name = "date_added", nullable = false)
    private Instant dateAdded;

    @Column(name = "date_last_updated", nullable = false)
    private Instant dateLastUpdated;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;
}

