package com.cloud.computing.service;

import com.cloud.computing.dto.product.ProductCreateRequest;
import com.cloud.computing.dto.product.ProductPatchRequest;
import com.cloud.computing.dto.product.ProductResponse;
import com.cloud.computing.dto.product.ProductUpdateRequest;
import com.cloud.computing.entity.Product;
import com.cloud.computing.exception.product.ProductAlreadyExistsException;
import com.cloud.computing.exception.product.ProductNotFoundException;
import com.cloud.computing.exception.product.UnauthorizedProductAccessException;
import com.cloud.computing.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
public class ProductService {
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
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

    public void deleteProduct(Long productId, Long authenticatedUserId) {
        // Find product or throw exception if not found
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found"));

        // Check if user owns this product
        if (!product.getOwnerUserId().equals(authenticatedUserId)) {
            throw new UnauthorizedProductAccessException("You can only delete your own products");
        }

        productRepository.delete(product);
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
