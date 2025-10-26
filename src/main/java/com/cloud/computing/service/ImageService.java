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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Service
public class ImageService {

    private static final Logger logger = LoggerFactory.getLogger(ImageService.class);
    private final ImageRepository imageRepository;
    private final ProductRepository productRepository;
    private final S3Service s3Service;
    private final MetricsService metricsService;

    private static final List<String> ALLOWED_CONTENT_TYPES = Arrays.asList(
            "image/jpeg", "image/jpg", "image/png"
    );

    public ImageService(ImageRepository imageRepository,
                        ProductRepository productRepository,
                        S3Service s3Service,
                        MetricsService metricsService) {
        this.imageRepository = imageRepository;
        this.productRepository = productRepository;
        this.s3Service = s3Service;
        this.metricsService = metricsService;
    }

    public ImageResponse uploadImage(Long productId, MultipartFile file, Long userId) throws IOException {
        // Verify product exists and user owns it
        long dbStartTime = System.currentTimeMillis();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));
        metricsService.recordDbQueryTime("findProductById", dbStartTime);

        if (!product.getOwnerUserId().equals(userId)) {
            throw new UnauthorizedProductAccessException("You can only upload images to your own products");
        }

        // Validate file type
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new InvalidFileTypeException("Invalid file type. Only JPEG, JPG, and PNG are allowed");
        }

        // Upload to S3
        logger.info("Uploading file to S3: {}", file.getOriginalFilename());
        long s3StartTime = System.currentTimeMillis();
        String s3Key = s3Service.uploadFile(
                userId,
                file.getOriginalFilename(),
                file.getInputStream(),
                contentType,
                file.getSize()
        );
        metricsService.recordS3OperationTime("uploadFile", s3StartTime);
        logger.info("File uploaded to S3 successfully: {}", s3Key);

        // Save metadata to database
        Image image = new Image();
        image.setProductId(productId);
        image.setUserId(userId);
        image.setFileName(file.getOriginalFilename());
        image.setS3Key(s3Key);
        image.setContentType(contentType);
        image.setFileSize(file.getSize());
        image.setDateCreated(Instant.now());

        dbStartTime = System.currentTimeMillis();
        Image savedImage = imageRepository.save(image);
        metricsService.recordDbQueryTime("saveImage", dbStartTime);

        return toImageResponse(savedImage);
    }

    public List<ImageResponse> getProductImages(Long productId) {
        // Verify product exists
        long dbStartTime = System.currentTimeMillis();
        if (!productRepository.existsById(productId)) {
            metricsService.recordDbQueryTime("checkProductExists", dbStartTime);
            throw new ProductNotFoundException("Product not found");
        }
        metricsService.recordDbQueryTime("checkProductExists", dbStartTime);

        dbStartTime = System.currentTimeMillis();
        List<Image> images = imageRepository.findByProductId(productId);
        metricsService.recordDbQueryTime("findImagesByProductId", dbStartTime);

        return images.stream()
                .map(this::toImageResponse)
                .toList();
    }

    public ImageResponse getImageById(Long productId, Long imageId) {
        // Verify product exists
        long dbStartTime = System.currentTimeMillis();
        if (!productRepository.existsById(productId)) {
            metricsService.recordDbQueryTime("checkProductExists", dbStartTime);
            throw new ProductNotFoundException("Product not found");
        }
        metricsService.recordDbQueryTime("checkProductExists", dbStartTime);

        dbStartTime = System.currentTimeMillis();
        Image image = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ImageNotFoundException("Image not found"));
        metricsService.recordDbQueryTime("findImageById", dbStartTime);

        return toImageResponse(image);
    }

    public void deleteImage(Long productId, Long imageId, Long userId) {
        // Verify product exists and user owns it
        long dbStartTime = System.currentTimeMillis();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));
        metricsService.recordDbQueryTime("findProductById", dbStartTime);

        if (!product.getOwnerUserId().equals(userId)) {
            throw new UnauthorizedProductAccessException("You can only delete images from your own products");
        }

        // Find image
        dbStartTime = System.currentTimeMillis();
        Image image = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ImageNotFoundException("Image not found"));
        metricsService.recordDbQueryTime("findImageById", dbStartTime);

        // Verify user owns the image
        if (!image.getUserId().equals(userId)) {
            throw new UnauthorizedImageAccessException("You can only delete your own images");
        }

        // Delete from S3
        logger.info("Deleting file from S3: {}", image.getS3Key());
        long s3StartTime = System.currentTimeMillis();
        s3Service.deleteFile(image.getS3Key());
        metricsService.recordS3OperationTime("deleteFile", s3StartTime);
        logger.info("File deleted from S3 successfully: {}", image.getS3Key());

        // Delete from database (hard delete)
        dbStartTime = System.currentTimeMillis();
        imageRepository.delete(image);
        metricsService.recordDbQueryTime("deleteImage", dbStartTime);
    }

    private ImageResponse toImageResponse(Image image) {
        return new ImageResponse(
                image.getId(),
                image.getProductId(),
                image.getFileName(),
                image.getDateCreated().toString(),
                image.getS3Key()
        );
    }
}