package com.cloud.computing.dto.product;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ProductResponse(
        Long id,
        String name,
        String description,
        String sku,
        String manufacturer,
        Integer quantity,

        @JsonProperty("date_added")
        String dateAdded,

        @JsonProperty("date_last_updated")
        String dateLastUpdated,

        @JsonProperty("owner_user_id")
        Long ownerUserId
) {}
