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
import jakarta.servlet.http.HttpServletRequest;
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

    private final ImageService imageService;

    public ImageController(ImageService imageService) {
        this.imageService = imageService;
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
        if (productId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid product ID", request.getRequestURI());
        }

        if (file.isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "File cannot be empty", request.getRequestURI());
        }

        var principal = (UserPrincipal) auth.getPrincipal();
        try {
            ImageResponse imageResponse = imageService.uploadImage(productId, file, principal.id());
            return ResponseEntity.status(HttpStatus.CREATED).body(imageResponse);
        } catch (ProductNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), request.getRequestURI());
        } catch (InvalidFileTypeException | IllegalArgumentException e) {
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            System.err.println("===== IMAGE UPLOAD ERROR =====");
            System.err.println("Product ID: " + productId);
            System.err.println("User ID: " + principal.id());
            System.err.println("File name: " + file.getOriginalFilename());
            System.err.println("File size: " + file.getSize());
            System.err.println("Error type: " + e.getClass().getName());
            System.err.println("Error message: " + e.getMessage());
            e.printStackTrace();
            System.err.println("==============================");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    // GET - List All Images (PUBLIC)
    @GetMapping(produces = "application/json")
    public ResponseEntity<?> getProductImages(@PathVariable Long productId,
                                              HttpServletRequest request) {
        // Reject Authorization header on public endpoint
        String authz = request.getHeader("Authorization");
        if (authz != null && !authz.isBlank()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Authorization header is not allowed for this public endpoint",
                    request.getRequestURI());
        }

        if (productId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid product ID", request.getRequestURI());
        }

        if (request.getParameterMap().size() > 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        try {
            List<ImageResponse> images = imageService.getProductImages(productId);
            return ResponseEntity.ok(images);
        } catch (ProductNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    // GET - Single Image (PUBLIC)
    @GetMapping(value = "/{imageId}", produces = "application/json")
    public ResponseEntity<?> getImageById(@PathVariable Long productId,
                                          @PathVariable Long imageId,
                                          HttpServletRequest request) {
        // Reject Authorization header on public endpoint
        String authz = request.getHeader("Authorization");
        if (authz != null && !authz.isBlank()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Authorization header is not allowed for this public endpoint",
                    request.getRequestURI());
        }

        if (productId <= 0 || imageId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid product ID or image ID", request.getRequestURI());
        }

        if (request.getParameterMap().size() > 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        try {
            ImageResponse image = imageService.getImageById(productId, imageId);
            return ResponseEntity.ok(image);
        } catch (ProductNotFoundException | ImageNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    // DELETE - Delete Image (AUTHENTICATED)
    @DeleteMapping(value = "/{imageId}")
    public ResponseEntity<?> deleteImage(@PathVariable Long productId,
                                         @PathVariable Long imageId,
                                         Authentication auth,
                                         HttpServletRequest request) {
        if (productId <= 0 || imageId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid product ID or image ID", request.getRequestURI());
        }

        if (request.getParameterMap().size() > 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        var principal = (UserPrincipal) auth.getPrincipal();
        try {
            imageService.deleteImage(productId, imageId, principal.id());
            return ResponseEntity.noContent().build();
        } catch (ProductNotFoundException | ImageNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UnauthorizedProductAccessException | UnauthorizedImageAccessException e) {
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }
}