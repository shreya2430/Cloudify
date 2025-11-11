package com.cloud.computing.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.Instant;

@Entity
@Data
@Table(name = "users",
        indexes = {
                @Index(name = "idx_users_username", columnList = "username"),
                @Index(name = "idx_verification_token", columnList = "verification_token")
        }
)
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name="first_name", nullable = false)
    @Pattern(regexp = "^[A-Za-z]+$", message = "First name must contain only letters")
    private String firstName;

    @Column(name="last_name", nullable = false)
    @Pattern(regexp = "^[A-Za-z]+$", message = "Last name must contain only letters")
    private String lastName;

    @Column(name="password", nullable = false, length = 60)
    private String password;

    @Column(name="username", nullable = false, unique = true)
    @Email(message = "Username must be a valid email address")
    private String username;

    @Column(name = "account_created", nullable = false)
    private Instant accountCreated;

    @Column(name = "account_updated", nullable = false)
    private Instant accountUpdated;

    // ========== NEW FIELDS FOR EMAIL VERIFICATION ==========
    @Column(name = "email_verified", nullable = false)
    private Boolean emailVerified = false;

    @Column(name = "verification_token", length = 255)
    private String verificationToken;

    @Column(name = "token_expiry")
    private Instant tokenExpiry;
}