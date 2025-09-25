package com.cloud.computing.dto.product;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@JsonIgnoreProperties(ignoreUnknown = false)
public record ProductPatchRequest(
        String name,
        String description,
        String sku,
        String manufacturer,
        @Min(value = 0, message = "Quantity cannot be less than 0")
        @Max(value = 100, message = "Quantity cannot be greater than 100")
        Integer quantity,

        @JsonProperty("date_added")        @JsonIgnore String dateAdded,
        @JsonProperty("date_last_updated") @JsonIgnore String dateLastUpdated,
        @JsonProperty("owner_user_id")     @JsonIgnore Long ownerUserId
) {}
