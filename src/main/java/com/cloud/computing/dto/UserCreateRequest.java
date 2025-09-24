package com.cloud.computing.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(value = {"account_created", "account_updated"}, ignoreUnknown = false)
public record UserCreateRequest (
    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    String username,

    @NotBlank(message = "password is required")
    @Size(min = 8, message = "password must be at least 8 characters")
    String password,

    @JsonProperty("first_name")
    @NotBlank(message = "firstName is required")
    String firstName,

    @JsonProperty("last_name")
    @NotBlank(message = "lastName is required")
    String lastName
) {}
