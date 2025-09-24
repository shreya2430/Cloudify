package com.cloud.computing.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Data
@Table(name = "users",
        indexes = @Index(name = "idx_users_username", columnList = "username")
)
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name="first_name",nullable = false)
    private String firstName;

    @Column(name="last_name",nullable = false)
    private String lastName;

    @Column(name="password",nullable = false, length = 60)
    private String password;

    @Column(name="username", nullable = false, unique = true)
    private String username;

    @Column(name = "account_created", nullable = false)
    private Instant accountCreated;

    @Column(name = "account_updated", nullable = false)
    private Instant accountUpdated;
}
