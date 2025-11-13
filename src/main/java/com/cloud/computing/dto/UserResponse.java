package com.cloud.computing.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UserResponse(
    Long id,
    String username,
    @JsonProperty("first_name")
    String firstName,
    @JsonProperty("last_name")
    String lastName,
    @JsonProperty("account_created")
    String accountCreated,
    @JsonProperty("account_updated")
    String accountUpdated,
    @JsonProperty("email_verified")
    Boolean emailVerified
) {
}
