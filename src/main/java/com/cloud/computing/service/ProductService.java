package com.cloud.computing.service;

import com.cloud.computing.dto.product.ProductCreateRequest;
import com.cloud.computing.dto.product.ProductPatchRequest;
import com.cloud.computing.dto.product.ProductResponse;
import com.cloud.computing.dto.product.ProductUpdateRequest;
import com.cloud.computing.entity.Image;
import com.cloud.computing.entity.Product;
import com.cloud.computing.exception.product.ProductAlreadyExistsException;
import com.cloud.computing.exception.product.ProductNotFoundException;
import com.cloud.computing.exception.product.UnauthorizedProductAccessException;
import com.cloud.computing.repository.ImageRepository;
import com.cloud.computing.repository.ProductRepository;
import com.cloud.computing.s3.S3Service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final ImageRepository imageRepository;
    private final S3Service s3Service;

    public ProductService(ProductRepository productRepository,
                          ImageRepository imageRepository,
                          S3Service s3Service) {
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.s3Service = s3Service;
    }

    public ProductResponse createProduct(ProductCreateRequest request, Long ownerUserId) {
        // Check if product already exists with this SKU
        if (productRepository.existsBySkuIgnoreCase(request.sku())) {
            throw new ProductAlreadyExistsException("Product with SKU " + request.sku() + " already exists");
        }

        Instant now = Instant.now();
        Product product = new Product();

        // Set fields from request (only the ones we care about)
        product.setName(request.name());
        product.setDescription(request.description());
        product.setSku(request.sku().toUpperCase()); // Normalize SKU to uppercase
        product.setManufacturer(request.manufacturer());
        product.setQuantity(request.quantity());

        // Set system-managed fields (ignoring any provided in request)
        product.setDateAdded(now);
        product.setDateLastUpdated(now);
        product.setOwnerUserId(ownerUserId);

        Product savedProduct = productRepository.save(product);
        return toProductResponse(savedProduct);
    }

    public Optional<ProductResponse> getProductById(long productId) {
        return productRepository.findById(productId).map(this::toProductResponse);
    }

    public void updateProduct(ProductUpdateRequest request, Long productId, Long authenticatedUserId) {
        // Find product or throw exception if not found
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        // Check if user owns this product
        if (!product.getOwnerUserId().equals(authenticatedUserId)) {
            throw new UnauthorizedProductAccessException("You can only update your own products");
        }

        boolean hasChanges = false;

        // Update all fields (PUT requires complete object)
        if (!request.name().equals(product.getName())) {
            product.setName(request.name());
            hasChanges = true;
        }

        if (!request.description().equals(product.getDescription())) {
            product.setDescription(request.description());
            hasChanges = true;
        }

        String normalizedSku = request.sku().toUpperCase();
        if (!normalizedSku.equals(product.getSku())) {
            // Check if new SKU already exists for another product
            Optional<Product> existingProduct = productRepository.findBySkuIgnoreCase(normalizedSku);
            if (existingProduct.isPresent() && !existingProduct.get().getId().equals(productId)) {
                throw new ProductAlreadyExistsException("Product with SKU " + request.sku() + " already exists for another product, please choose a different SKU");
            }
            product.setSku(normalizedSku);
            hasChanges = true;
        }

        if (!request.manufacturer().equals(product.getManufacturer())) {
            product.setManufacturer(request.manufacturer());
            hasChanges = true;
        }

        if (!request.quantity().equals(product.getQuantity())) {
            product.setQuantity(request.quantity());
            hasChanges = true;
        }

        // Update date_last_updated timestamp and save only if changes were made
        if (hasChanges) {
            product.setDateLastUpdated(Instant.now());
            productRepository.save(product);
        }
    }

    public void patchProduct(ProductPatchRequest request, Long productId, Long authenticatedUserId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        if (!product.getOwnerUserId().equals(authenticatedUserId)) {
            throw new UnauthorizedProductAccessException("You can only update your own products");
        }

        boolean changed = false;

        if (request.name() != null) {
            if (request.name().isBlank()) throw new IllegalArgumentException("Product name is required");
            if (!request.name().equals(product.getName())) { product.setName(request.name().trim()); changed = true; }
        }

        if (request.description() != null) {
            if (request.description().isBlank()) throw new IllegalArgumentException("Product description is required");
            if (!request.description().equals(product.getDescription())) { product.setDescription(request.description().trim()); changed = true; }
        }

        if (request.sku() != null) {
            if (request.sku().isBlank()) throw new IllegalArgumentException("SKU is required");
            String normalizedSku = request.sku().trim().toUpperCase();
            if (!normalizedSku.equals(product.getSku())) {
                productRepository.findBySkuIgnoreCase(normalizedSku)
                        .filter(p -> !p.getId().equals(productId))
                        .ifPresent(p -> {
                            throw new ProductAlreadyExistsException("Product with SKU " + request.sku() + " already exists for another product, please choose a different SKU");
                        });
                product.setSku(normalizedSku);
                changed = true;
            }
        }

        if (request.manufacturer() != null) {
            if (request.manufacturer().isBlank()) throw new IllegalArgumentException("Manufacturer is required");
            if (!request.manufacturer().equals(product.getManufacturer())) { product.setManufacturer(request.manufacturer().trim()); changed = true; }
        }

        if (request.quantity() != null) {
            int q = request.quantity();
            if (q < 0 || q > 100) throw new IllegalArgumentException("Quantity must be between 0 and 100");
            if (!Integer.valueOf(q).equals(product.getQuantity())) { product.setQuantity(q); changed = true; }
        }

        if (changed) {
            product.setDateLastUpdated(Instant.now());
            productRepository.save(product);
        }
        else{
            throw new IllegalArgumentException("At least one field must be provided for PATCH");
        }
    }

    @Transactional
    public void deleteProduct(Long productId, Long userId) {
        // 1. Check if product exists
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        // 2. Check authorization
        if (!product.getOwnerUserId().equals(userId)) {
            throw new UnauthorizedProductAccessException("You don't have permission to delete this product");
        }

        // 3. Find all images associated with this product
        List<Image> images = imageRepository.findByProductId(productId);

        System.out.println("Found " + images.size() + " images associated with product " + productId);

        // 4. Delete each image from S3 and database
        for (Image image : images) {
            try {
                // Delete from S3
                s3Service.deleteFile(image.getS3Key());
                System.out.println("Deleted from S3: " + image.getS3Key());

                // Hard delete from database
                imageRepository.delete(image);
                System.out.println("Deleted from DB: image_id=" + image.getId());

            } catch (Exception e) {
                System.err.println("Failed to delete image: " + image.getS3Key());
                e.printStackTrace();
                // Continue with other images even if one fails
            }
        }

        // 5. delete the product (hard delete)
        productRepository.delete(product);
        System.out.println("Deleted product: product_id=" + productId);
    }

    private ProductResponse toProductResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getSku(),
                product.getManufacturer(),
                product.getQuantity(),
                product.getDateAdded().toString(),
                product.getDateLastUpdated().toString(),
                product.getOwnerUserId()
        );
    }
}
