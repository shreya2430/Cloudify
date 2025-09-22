package com.cloud.computing.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.OffsetDateTime;

@Entity
@Table(name = "health_checks",
        indexes = @Index(name = "idx_health_checks_datetime", columnList = "check_datetime")
)
@Data
public class Healthz {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "check_id")
    private long checkId;

    @Column(name = "check_datetime", nullable = false,
    columnDefinition = "TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP",
    insertable = false,
    updatable = false)
    private OffsetDateTime checkDateTime;
}
