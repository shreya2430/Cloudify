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
import com.cloud.computing.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/v1/product")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping(consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> createProduct(@Valid @RequestBody ProductCreateRequest request,
                                           Authentication auth,
                                           HttpServletRequest httpRequest) {

        if (!httpRequest.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", httpRequest.getRequestURI());
        }

        String authz = httpRequest.getHeader("Authorization");
        if (authz != null && !authz.isBlank()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Authorization header is not allowed for this public endpoint",
                    httpRequest.getRequestURI());
        }

        var principal = (UserPrincipal) auth.getPrincipal();

        try {
            ProductResponse product = productService.createProduct(request, principal.id());
            return ResponseEntity.status(HttpStatus.CREATED).body(product);
        } catch (ProductAlreadyExistsException | IllegalArgumentException e) {
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), httpRequest.getRequestURI());
        }
    }

    @GetMapping(value = "/{productId}", produces = "application/json")
    public ResponseEntity<?> getProduct(@PathVariable long productId,
                                        HttpServletRequest request) {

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

        if (!request.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        if (hasRequestBody(request)) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Request body is not allowed for GET requests", request.getRequestURI());
        }

        ProductResponse product = productService.getProductById(productId)
                .orElse(null);

        if (product == null) {
            return createErrorResponse(HttpStatus.NOT_FOUND,
                    "Product not found", request.getRequestURI());
        }

        return ResponseEntity.ok(product);
    }

    @PutMapping(value = "/{productId}", consumes = "application/json")
    public ResponseEntity<?> updateProduct(@PathVariable long productId,
                                           @Valid @RequestBody ProductUpdateRequest request,
                                           Authentication auth,
                                           HttpServletRequest httpRequest) {

        if (productId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid product ID", httpRequest.getRequestURI());
        }

        if (!httpRequest.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", httpRequest.getRequestURI());
        }

        var principal = (UserPrincipal) auth.getPrincipal();

        try {
            productService.updateProduct(request, productId, principal.id());
            return ResponseEntity.noContent().build();
        } catch (ProductNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), httpRequest.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), httpRequest.getRequestURI());
        } catch (ProductAlreadyExistsException e) {
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), httpRequest.getRequestURI());
        }
    }

    @PatchMapping(value = "/{productId}", consumes = "application/json")
    public ResponseEntity<?> patchProduct(@PathVariable long productId,
                                          @Valid @RequestBody ProductPatchRequest request,
                                          Authentication auth,
                                          HttpServletRequest httpRequest) {

        if (productId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid product ID", httpRequest.getRequestURI());
        }

        if (!httpRequest.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", httpRequest.getRequestURI());
        }

        var principal = (UserPrincipal) auth.getPrincipal();

        try {
            productService.patchProduct(request, productId, principal.id());
            return ResponseEntity.noContent().build();
        } catch (ProductNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), httpRequest.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), httpRequest.getRequestURI());
        } catch (ProductAlreadyExistsException e) {
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), httpRequest.getRequestURI());
        } catch (IllegalArgumentException e) {
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), httpRequest.getRequestURI());
        }
    }

    @DeleteMapping(value = "/{productId}")
    public ResponseEntity<?> deleteProduct(@PathVariable long productId,
                                           Authentication auth,
                                           HttpServletRequest request) {

        if (productId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid product ID", request.getRequestURI());
        }

        if (!request.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        if (hasRequestBody(request)) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Request body is not allowed for DELETE requests", request.getRequestURI());
        }

        var principal = (UserPrincipal) auth.getPrincipal();

        try {
            productService.deleteProduct(productId, principal.id());
            return ResponseEntity.noContent().build();
        } catch (ProductNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UnauthorizedProductAccessException e) {
            return createErrorResponse(HttpStatus.FORBIDDEN, e.getMessage(), request.getRequestURI());
        }
    }

    @GetMapping(value = "/{productId}/**", produces = "application/json")
    public ResponseEntity<?> getProductWithExtraPath(@PathVariable long productId,
                                                     HttpServletRequest request) {
        return createErrorResponse(HttpStatus.BAD_REQUEST,
                "Extra path segments are not allowed for this endpoint",
                request.getRequestURI());
    }

    @RequestMapping(value = "/{productId}", method = RequestMethod.HEAD)
    public ResponseEntity<?> handleHeadById(@PathVariable long productId, HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "HEAD method is not allowed", request.getRequestURI());
    }

    @RequestMapping(method = RequestMethod.HEAD)
    public ResponseEntity<?> handleHead(HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "HEAD method is not allowed", request.getRequestURI());
    }

    @RequestMapping(value = "/{productId}", method = RequestMethod.OPTIONS)
    public ResponseEntity<?> handleOptionsById(@PathVariable long productId, HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "OPTIONS method is not allowed", request.getRequestURI());
    }

    @RequestMapping(method = RequestMethod.OPTIONS)
    public ResponseEntity<?> handleOptions(HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "OPTIONS method is not allowed", request.getRequestURI());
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
}