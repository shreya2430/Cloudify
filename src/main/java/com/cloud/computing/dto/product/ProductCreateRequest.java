package com.cloud.computing.dto.product;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = false)
public record ProductCreateRequest(
        @NotBlank(message = "Product name is required")
        String name,

        @NotBlank(message = "Product description is required")
        String description,

        @NotBlank(message = "SKU is required")
        String sku,

        @NotBlank(message = "Manufacturer is required")
        String manufacturer,

        @NotNull(message = "Quantity is required")
        @Min(value = 0, message = "Quantity cannot be less than 0")
        @Max(value = 100, message = "Quantity cannot be more than 100")
        Integer quantity,

        // These fields are accepted in JSON but ignored in processing (system-managed)
        @JsonProperty("date_added")
        @JsonIgnore
        String dateAdded,

        @JsonProperty("date_last_updated")
        @JsonIgnore
        String dateLastUpdated,

        @JsonProperty("owner_user_id")
        @JsonIgnore
        Long ownerUserId
) {}
