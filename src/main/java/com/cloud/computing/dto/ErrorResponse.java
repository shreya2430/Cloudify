package com.cloud.computing.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ErrorResponse(
        @JsonProperty("status")
        int status,

        @JsonProperty("error")
        String error,

        @JsonProperty("message")
        String message,

        @JsonProperty("timestamp")
        String timestamp,

        @JsonProperty("path")
        String path
) {}
