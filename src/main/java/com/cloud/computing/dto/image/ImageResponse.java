package com.cloud.computing.dto.image;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ImageResponse(
        @JsonProperty("image_id")
        Long imageId,

        @JsonProperty("product_id")
        Long productId,

        @JsonProperty("file_name")
        String fileName,

        @JsonProperty("date_created")
        String dateCreated,

        @JsonProperty("s3_bucket_path")
        String s3BucketPath
) {}