package com.cloud.computing.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UserUpdateResponse(
    @JsonProperty("first_name")
    String firstName,
    @JsonProperty("last_name")
    String lastName,
    String password,
    String username){
}
