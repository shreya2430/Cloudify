package com.cloud.computing.controller;

import com.cloud.computing.config.UserPrincipal;
import com.cloud.computing.dto.ErrorResponse;
import com.cloud.computing.dto.image.ImageResponse;
import com.cloud.computing.exception.image.ImageNotFoundException;
import com.cloud.computing.exception.image.InvalidFileTypeException;
import com.cloud.computing.exception.image.UnauthorizedImageAccessException;
import com.cloud.computing.exception.product.ProductNotFoundException;
import com.cloud.computing.exception.product.UnauthorizedProductAccessException;
import com.cloud.computing.service.ImageService;
import com.cloud.computing.service.MetricsService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/v1/product/{productId}/image")
public class ImageController {

    private static final Logger logger = LoggerFactory.getLogger(ImageController.class);
    private final ImageService imageService;
    private final MetricsService metricsService;

    public ImageController(ImageService imageService, MetricsService metricsService) {
        this.imageService = imageService;
        this.metricsService = metricsService;
    }

    private ResponseEntity<ErrorResponse> createErrorResponse(HttpStatus status, String message, String path) {
        ErrorResponse errorResponse = new ErrorResponse(
                status.value(),
                status.getReasonPhrase(),
                message,
                Instant.now().toString(),
                path
        );
        return ResponseEntity.status(status).body(errorResponse);
    }

    // POST - Upload Image (AUTHENTICATED)
    @PostMapping(consumes = "multipart/form-data", produces = "application/json")
    public ResponseEntity<?> uploadImage(@PathVariable Long productId,
                                         @RequestParam("file") MultipartFile file,
                                         Authentication auth,
                                         HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}/image";
        String method = "POST";

        logger.info("POST request received at {} for productId: {}", endpoint, productId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (productId <= 0) {
                logger.warn("Invalid product ID provided: {}", productId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID", request.getRequestURI());
            }

            if (file.isEmpty()) {
                logger.warn("Empty file uploaded for productId: {}", productId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "File cannot be empty", request.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            logger.info("User {} attempting to upload image for product {}, filename: {}, size: {} bytes",
                    principal.id(), productId, file.getOriginalFilename(), file.getSize());

            ImageResponse imageResponse = imageService.uploadImage(productId, file, principal.id());
            logger.info("Image uploaded successfully: imageId={}, productId={}, userId={}",
                    imageResponse.imageId(), productId, principal.id());
            return ResponseEntity.status(HttpStatus.CREATED).body(imageResponse);

        } catch (ProductNotFoundException e) {
            logger.error("Product not found during image upload: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            logger.error("Unauthorized product access during image upload: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), request.getRequestURI());
        } catch (InvalidFileTypeException | IllegalArgumentException e) {
            logger.error("Invalid file type or argument during image upload: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during image upload for productId {}: ", productId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("POST {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    // GET - List All Images (PUBLIC)
    @GetMapping(produces = "application/json")
    public ResponseEntity<?> getProductImages(@PathVariable Long productId,
                                              HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}/image";
        String method = "GET";

        logger.info("GET request received at {} for productId: {}", endpoint, productId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            // Reject Authorization header on public endpoint
            String authz = request.getHeader("Authorization");
            if (authz != null && !authz.isBlank()) {
                logger.warn("Authorization header provided on public image list endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Authorization header is not allowed for this public endpoint",
                        request.getRequestURI());
            }

            if (productId <= 0) {
                logger.warn("Invalid product ID provided: {}", productId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID", request.getRequestURI());
            }

            if (request.getParameterMap().size() > 0) {
                logger.warn("Query parameters provided on image list endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            List<ImageResponse> images = imageService.getProductImages(productId);
            logger.info("Retrieved {} images for product {}", images.size(), productId);
            return ResponseEntity.ok(images);

        } catch (ProductNotFoundException e) {
            logger.error("Product not found during image retrieval: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during image list retrieval for productId {}: ", productId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("GET {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    // GET - Single Image (PUBLIC)
    @GetMapping(value = "/{imageId}", produces = "application/json")
    public ResponseEntity<?> getImageById(@PathVariable Long productId,
                                          @PathVariable Long imageId,
                                          HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}/image/{imageId}";
        String method = "GET";

        logger.info("GET request received at {} for productId: {}, imageId: {}", endpoint, productId, imageId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            // Reject Authorization header on public endpoint
            String authz = request.getHeader("Authorization");
            if (authz != null && !authz.isBlank()) {
                logger.warn("Authorization header provided on public image detail endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Authorization header is not allowed for this public endpoint",
                        request.getRequestURI());
            }

            if (productId <= 0 || imageId <= 0) {
                logger.warn("Invalid product ID or image ID provided: productId={}, imageId={}", productId, imageId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID or image ID", request.getRequestURI());
            }

            if (request.getParameterMap().size() > 0) {
                logger.warn("Query parameters provided on image detail endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            ImageResponse image = imageService.getImageById(productId, imageId);
            logger.info("Retrieved image {} for product {}", imageId, productId);
            return ResponseEntity.ok(image);

        } catch (ProductNotFoundException | ImageNotFoundException e) {
            logger.error("Product or image not found: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during image detail retrieval for productId {}, imageId {}: ",
                    productId, imageId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("GET {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    // DELETE - Delete Image (AUTHENTICATED)
    @DeleteMapping(value = "/{imageId}")
    public ResponseEntity<?> deleteImage(@PathVariable Long productId,
                                         @PathVariable Long imageId,
                                         Authentication auth,
                                         HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}/image/{imageId}";
        String method = "DELETE";

        logger.info("DELETE request received at {} for productId: {}, imageId: {}", endpoint, productId, imageId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (productId <= 0 || imageId <= 0) {
                logger.warn("Invalid product ID or image ID provided: productId={}, imageId={}", productId, imageId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID or image ID", request.getRequestURI());
            }

            if (request.getParameterMap().size() > 0) {
                logger.warn("Query parameters provided on image delete endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            logger.info("User {} attempting to delete image {} for product {}", principal.id(), imageId, productId);

            imageService.deleteImage(productId, imageId, principal.id());
            logger.info("Image deleted successfully: imageId={}, productId={}, userId={}",
                    imageId, productId, principal.id());
            return ResponseEntity.noContent().build();

        } catch (ProductNotFoundException | ImageNotFoundException e) {
            logger.error("Product or image not found during deletion: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UnauthorizedProductAccessException | UnauthorizedImageAccessException e) {
            logger.error("Unauthorized access during image deletion: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during image deletion for productId {}, imageId {}: ",
                    productId, imageId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("DELETE {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }
}