package com.cloud.computing.controller;

import com.cloud.computing.config.UserPrincipal;
import com.cloud.computing.dto.ErrorResponse;
import com.cloud.computing.dto.product.ProductCreateRequest;
import com.cloud.computing.dto.product.ProductPatchRequest;
import com.cloud.computing.dto.product.ProductResponse;
import com.cloud.computing.dto.product.ProductUpdateRequest;
import com.cloud.computing.exception.product.ProductAlreadyExistsException;
import com.cloud.computing.exception.product.ProductNotFoundException;
import com.cloud.computing.exception.product.UnauthorizedProductAccessException;
import com.cloud.computing.service.MetricsService;
import com.cloud.computing.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/v1/product")
public class ProductController {

    private static final Logger logger = LoggerFactory.getLogger(ProductController.class);
    private final ProductService productService;
    private final MetricsService metricsService;

    public ProductController(ProductService productService, MetricsService metricsService) {
        this.productService = productService;
        this.metricsService = metricsService;
    }

    private static HttpHeaders allowForProductId() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.ALLOW, "GET, PUT, PATCH, DELETE");
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }

    private static HttpHeaders allowForProductRoot() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.ALLOW, "POST");
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }

    private boolean hasRequestBody(HttpServletRequest request) {
        String contentLength = request.getHeader("Content-Length");
        String transferEncoding = request.getHeader("Transfer-Encoding");
        return (contentLength != null && !contentLength.equals("0")) ||
                (transferEncoding != null && transferEncoding.toLowerCase().contains("chunked"));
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

    @PostMapping(consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> createProduct(@Valid @RequestBody ProductCreateRequest request,
                                           Authentication auth,
                                           HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product";
        String method = "POST";

        logger.info("POST request received at {}", endpoint);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (!httpRequest.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided on product creation endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", httpRequest.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            logger.info("User {} attempting to create product: {}", principal.id(), request.name());

            ProductResponse product = productService.createProduct(request, principal.id());
            logger.info("Product created successfully: productId={}, userId={}", product.id(), principal.id());
            return ResponseEntity.status(HttpStatus.CREATED).body(product);

        } catch (ProductAlreadyExistsException | IllegalArgumentException e) {
            logger.error("Product creation failed: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), httpRequest.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during product creation: ", e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("POST {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    @GetMapping(value = "/{productId}", produces = "application/json")
    public ResponseEntity<?> getProduct(@PathVariable long productId,
                                        HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}";
        String method = "GET";

        logger.info("GET request received at {} for productId: {}", endpoint, productId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            // Reject Authorization header on public endpoint
            String authz = request.getHeader("Authorization");
            if (authz != null && !authz.isBlank()) {
                logger.warn("Authorization header provided on public product endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Authorization header is not allowed for this public endpoint",
                        request.getRequestURI());
            }

            if (productId <= 0) {
                logger.warn("Invalid product ID provided: {}", productId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID", request.getRequestURI());
            }

            if (!request.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided on product detail endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            if (hasRequestBody(request)) {
                logger.warn("Request body provided in GET request at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Request body is not allowed for GET requests", request.getRequestURI());
            }

            ProductResponse product = productService.getProductById(productId).orElse(null);
            if (product == null) {
                logger.warn("Product not found: {}", productId);
                return createErrorResponse(HttpStatus.NOT_FOUND,
                        "Product not found", request.getRequestURI());
            }

            logger.info("Product retrieved successfully: {}", productId);
            return ResponseEntity.ok(product);

        } catch (Exception e) {
            logger.error("Service unavailable during product retrieval for productId {}: ", productId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("GET {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    @GetMapping(value = "/{productId}/**", produces = "application/json")
    public ResponseEntity<?> getProductWithExtraPath(@PathVariable long productId,
                                                     HttpServletRequest request) {
        logger.warn("Extra path segments provided after /v1/product/{}", productId);
        return createErrorResponse(HttpStatus.BAD_REQUEST,
                "Extra path segments are not allowed for this endpoint",
                request.getRequestURI());
    }

    @PutMapping(value = "/{productId}", consumes = "application/json")
    public ResponseEntity<?> updateProduct(@PathVariable long productId,
                                           @Valid @RequestBody ProductUpdateRequest request,
                                           Authentication auth,
                                           HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}";
        String method = "PUT";

        logger.info("PUT request received at {} for productId: {}", endpoint, productId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (productId <= 0) {
                logger.warn("Invalid product ID provided: {}", productId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID", httpRequest.getRequestURI());
            }

            if (!httpRequest.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided on product update endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", httpRequest.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            logger.info("User {} attempting to update product {}", principal.id(), productId);

            productService.updateProduct(request, productId, principal.id());
            logger.info("Product updated successfully: productId={}, userId={}", productId, principal.id());
            return ResponseEntity.noContent().build();

        } catch (ProductNotFoundException e) {
            logger.error("Product not found during update: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), httpRequest.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            logger.error("Unauthorized product access during update: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), httpRequest.getRequestURI());
        } catch (ProductAlreadyExistsException e) {
            logger.error("Product already exists during update: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), httpRequest.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during product update for productId {}: ", productId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("PUT {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    @PatchMapping(value = "/{productId}", consumes = "application/json")
    public ResponseEntity<?> patchProduct(@PathVariable long productId,
                                          @Valid @RequestBody ProductPatchRequest request,
                                          Authentication auth,
                                          HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}";
        String method = "PATCH";

        logger.info("PATCH request received at {} for productId: {}", endpoint, productId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (productId <= 0) {
                logger.warn("Invalid product ID provided: {}", productId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID", httpRequest.getRequestURI());
            }

            if (!httpRequest.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided on product patch endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", httpRequest.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            logger.info("User {} attempting to patch product {}", principal.id(), productId);

            productService.patchProduct(request, productId, principal.id());
            logger.info("Product patched successfully: productId={}, userId={}", productId, principal.id());
            return ResponseEntity.noContent().build();

        } catch (ProductNotFoundException e) {
            logger.error("Product not found during patch: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), httpRequest.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            logger.error("Unauthorized product access during patch: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), httpRequest.getRequestURI());
        } catch (ProductAlreadyExistsException | IllegalArgumentException e) {
            logger.error("Product patch failed: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), httpRequest.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during product patch for productId {}: ", productId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("PATCH {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    @DeleteMapping(value = "/{productId}")
    public ResponseEntity<?> deleteProduct(@PathVariable long productId,
                                           Authentication auth,
                                           HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/product/{productId}";
        String method = "DELETE";

        logger.info("DELETE request received at {} for productId: {}", endpoint, productId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (productId <= 0) {
                logger.warn("Invalid product ID provided: {}", productId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid product ID", request.getRequestURI());
            }

            if (!request.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided on product delete endpoint");
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            if (hasRequestBody(request)) {
                logger.warn("Request body provided in DELETE request at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Request body is not allowed for DELETE requests", request.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            logger.info("User {} attempting to delete product {}", principal.id(), productId);

            productService.deleteProduct(productId, principal.id());
            logger.info("Product deleted successfully: productId={}, userId={}", productId, principal.id());
            return ResponseEntity.noContent().build();

        } catch (ProductNotFoundException e) {
            logger.error("Product not found during deletion: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            logger.error("Unauthorized product access during deletion: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during product deletion for productId {}: ", productId, e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("DELETE {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    /* Wrong methods → 405 (no body) */

    @PostMapping("/{productId}")
    public ResponseEntity<Void> postNotAllowedOnGetPath(@PathVariable long productId) {
        logger.warn("Invalid POST method used on /v1/product/{}", productId);
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForProductId())
                .build();
    }

    // HEAD/OPTIONS on /v1/product/{id} -> 405 (no body)
    @RequestMapping(value = "/{productId}", method = {RequestMethod.HEAD, RequestMethod.OPTIONS})
    public ResponseEntity<Void> productIdHeadOptions(@PathVariable long productId) {
        logger.warn("Invalid HEAD/OPTIONS method used on /v1/product/{}", productId);
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForProductId())
                .build();
    }

    // HEAD/OPTIONS on /v1/product -> 405 (no body)
    @RequestMapping(method = {RequestMethod.HEAD, RequestMethod.OPTIONS})
    public ResponseEntity<Void> productRootHeadOptions() {
        logger.warn("Invalid HEAD/OPTIONS method used on /v1/product");
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForProductRoot())
                .build();
    }
}