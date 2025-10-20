package com.cloud.computing.dto.image;

public record ImageResponse(
        Long imageId,
        Long productId,
        String fileName,
        String s3Key,
        String contentType,
        Long fileSize,
        String uploadDate
) {}
