package com.cloud.computing.service;

import com.cloud.computing.dto.image.ImageResponse;
import com.cloud.computing.entity.Image;
import com.cloud.computing.entity.Product;
import com.cloud.computing.exception.image.ImageNotFoundException;
import com.cloud.computing.exception.image.InvalidFileTypeException;
import com.cloud.computing.exception.image.UnauthorizedImageAccessException;
import com.cloud.computing.exception.product.ProductNotFoundException;
import com.cloud.computing.exception.product.UnauthorizedProductAccessException;
import com.cloud.computing.repository.ImageRepository;
import com.cloud.computing.repository.ProductRepository;
import com.cloud.computing.s3.S3Service;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Service
public class ImageService {

    private final ImageRepository imageRepository;
    private final ProductRepository productRepository;
    private final S3Service s3Service;

    private static final List<String> ALLOWED_CONTENT_TYPES = Arrays.asList(
            "image/jpeg", "image/jpg", "image/png"
    );

    public ImageService(ImageRepository imageRepository,
                        ProductRepository productRepository,
                        S3Service s3Service) {
        this.imageRepository = imageRepository;
        this.productRepository = productRepository;
        this.s3Service = s3Service;
    }

    public ImageResponse uploadImage(Long productId, MultipartFile file, Long userId) throws IOException {
        // Verify product exists and user owns it
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        if (!product.getOwnerUserId().equals(userId)) {
            throw new UnauthorizedProductAccessException("You can only upload images to your own products");
        }

        // Validate file type
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new InvalidFileTypeException("Invalid file type. Only JPEG, JPG, and PNG are allowed");
        }

        // Upload to S3
        String s3Key = s3Service.uploadFile(
                userId,
                file.getOriginalFilename(),
                file.getInputStream(),
                contentType,
                file.getSize()
        );

        // Save metadata to database
        Image image = new Image();
        image.setProductId(productId);
        image.setUserId(userId);
        image.setFileName(file.getOriginalFilename());
        image.setS3Key(s3Key);
        image.setContentType(contentType);
        image.setFileSize(file.getSize());
        image.setUploadDate(Instant.now());

        Image savedImage = imageRepository.save(image);
        return toImageResponse(savedImage);
    }

    public List<ImageResponse> getProductImages(Long productId) {
        // Verify product exists
        if (!productRepository.existsById(productId)) {
            throw new ProductNotFoundException("Product not found");
        }

        return imageRepository.findByProductId(productId)
                .stream()
                .map(this::toImageResponse)
                .toList();
    }

    public ImageResponse getImageById(Long productId, Long imageId) {
        // Verify product exists
        if (!productRepository.existsById(productId)) {
            throw new ProductNotFoundException("Product not found");
        }

        Image image = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ImageNotFoundException("Image not found"));

        return toImageResponse(image);
    }

    public void deleteImage(Long productId, Long imageId, Long userId) {
        // Verify product exists and user owns it
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        if (!product.getOwnerUserId().equals(userId)) {
            throw new UnauthorizedProductAccessException("You can only delete images from your own products");
        }

        // Find image
        Image image = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ImageNotFoundException("Image not found"));

        // Verify user owns the image
        if (!image.getUserId().equals(userId)) {
            throw new UnauthorizedImageAccessException("You can only delete your own images");
        }

        // Delete from S3
        s3Service.deleteFile(image.getS3Key());

        // Delete from database (hard delete)
        imageRepository.delete(image);
    }

    private ImageResponse toImageResponse(Image image) {
        return new ImageResponse(
                image.getId(),
                image.getProductId(),
                image.getFileName(),
                image.getS3Key(),
                image.getContentType(),
                image.getFileSize(),
                image.getUploadDate().toString()
        );
    }
}