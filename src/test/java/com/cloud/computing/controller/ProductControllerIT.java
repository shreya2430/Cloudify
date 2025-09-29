package com.cloud.computing.controller;

import com.cloud.computing.BaseIntegrationTest;
import com.cloud.computing.dto.ErrorResponse;
import com.cloud.computing.dto.UserCreateRequest;
import com.cloud.computing.dto.UserResponse;
import com.cloud.computing.dto.product.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;

import java.util.Base64;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Product API Integration Tests")
class ProductControllerIT extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_EMAIL = "testuser@example.com";
    private static final String TEST_PASSWORD = "password123";
    private static final String TEST_FIRST_NAME = "Test";
    private static final String TEST_LAST_NAME = "User";

    @Test
    @DisplayName("POST /v1/product should create product successfully with valid data")
    void testCreateProductSuccess() throws JsonProcessingException {
        UserResponse user = createTestUser();
        String url = getBaseUrl() + "/v1/product";

        ProductCreateRequest request = new ProductCreateRequest(
                "Test Product",
                "Test Description",
                "TEST-SKU-001",
                "Test Manufacturer",
                50,
                null, null, null
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ProductResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ProductResponse.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());

        ProductResponse product = response.getBody();
        assertNotNull(product.id());
        assertEquals("Test Product", product.name());
        assertEquals("Test Description", product.description());
        assertEquals("TEST-SKU-001", product.sku()); // SKU normalized to uppercase
        assertEquals("Test Manufacturer", product.manufacturer());
        assertEquals(50, product.quantity());
        assertEquals(user.id(), product.ownerUserId());
        assertNotNull(product.dateAdded());
        assertNotNull(product.dateLastUpdated());

        assertEquals(MediaType.APPLICATION_JSON, response.getHeaders().getContentType());
    }

    @Test
    @DisplayName("POST /v1/product should create products with boundary values")
    void testCreateProductWithBoundaryValues() throws JsonProcessingException {
        UserResponse user = createTestUser();
        String url = getBaseUrl() + "/v1/product";
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");

        // Test minimum quantity (0)
        ProductCreateRequest minQuantityRequest = new ProductCreateRequest(
                "Min Quantity Product", "Description", "MIN-SKU", "Manufacturer", 0, null, null, null
        );
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(minQuantityRequest), headers);
        ResponseEntity<ProductResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ProductResponse.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(0, response.getBody().quantity());

        // Test maximum quantity (100)
        ProductCreateRequest maxQuantityRequest = new ProductCreateRequest(
                "Max Quantity Product", "Description", "MAX-SKU", "Manufacturer", 100, null, null, null
        );
        entity = new HttpEntity<>(objectMapper.writeValueAsString(maxQuantityRequest), headers);
        response = restTemplate.exchange(url, HttpMethod.POST, entity, ProductResponse.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(100, response.getBody().quantity());
    }

    // POSITIVE TEST CASES - RETRIEVAL
    @Test
    @DisplayName("GET /v1/product/{id} should return product successfully without authentication")
    void testGetProductSuccess() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse createdProduct = createTestProduct(user, "GET-TEST-SKU");

        String url = getBaseUrl() + "/v1/product/" + createdProduct.id();

        ResponseEntity<ProductResponse> response = restTemplate.getForEntity(url, ProductResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        ProductResponse product = response.getBody();
        assertEquals(createdProduct.id(), product.id());
        assertEquals(createdProduct.name(), product.name());
        assertEquals(createdProduct.sku(), product.sku());
        assertEquals(createdProduct.ownerUserId(), product.ownerUserId());
    }

    // POSITIVE TEST CASES - UPDATE (PUT)
    @Test
    @DisplayName("PUT /v1/product/{id} should update product successfully")
    void testUpdateProductSuccess() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse createdProduct = createTestProduct(user, "UPDATE-TEST-SKU");

        String url = getBaseUrl() + "/v1/product/" + createdProduct.id();
        ProductUpdateRequest updateRequest = new ProductUpdateRequest(
                "Updated Product Name",
                "Updated Description",
                "UPDATED-SKU",
                "Updated Manufacturer",
                75,
                null, null, null
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.PUT, entity, Void.class);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        ProductResponse updatedProduct = getProductById(createdProduct.id());
        assertEquals("Updated Product Name", updatedProduct.name());
        assertEquals("UPDATED-SKU", updatedProduct.sku());
        assertEquals(75, updatedProduct.quantity());
        assertNotEquals(createdProduct.dateLastUpdated(), updatedProduct.dateLastUpdated());
    }

    // POSITIVE TEST CASES - PARTIAL UPDATE (PATCH)
    @Test
    @DisplayName("PATCH /v1/product/{id} should partially update product successfully")
    void testPatchProductSuccess() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse createdProduct = createTestProduct(user, "PATCH-TEST-SKU");

        String url = getBaseUrl() + "/v1/product/" + createdProduct.id();
        ProductPatchRequest patchRequest = new ProductPatchRequest(
                "Patched Product Name", null, null, null, null, null, null, null
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(patchRequest), headers);

        ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.PATCH, entity, Void.class);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());

        ProductResponse updatedProduct = getProductById(createdProduct.id());
        assertEquals("Patched Product Name", updatedProduct.name());
        assertEquals(createdProduct.sku(), updatedProduct.sku()); // Unchanged
        assertEquals(createdProduct.quantity(), updatedProduct.quantity()); // Unchanged
    }

    @Test
    @DisplayName("PATCH /v1/product/{id} should update different fields independently")
    void testPatchProductIndependentFields() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse createdProduct = createTestProduct(user, "PATCH-INDEPENDENT-SKU");

        String url = getBaseUrl() + "/v1/product/" + createdProduct.id();
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");

        ProductPatchRequest quantityPatch = new ProductPatchRequest(
                null, null, null, null, 25, null, null, null
        );
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(quantityPatch), headers);

        ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.PATCH, entity, Void.class);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());

        ProductResponse updatedProduct = getProductById(createdProduct.id());
        assertEquals(25, updatedProduct.quantity());
        assertEquals(createdProduct.name(), updatedProduct.name()); // Unchanged
    }

    // POSITIVE TEST CASES - DELETION
    @Test
    @DisplayName("DELETE /v1/product/{id} should delete product successfully")
    void testDeleteProductSuccess() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse createdProduct = createTestProduct(user, "DELETE-TEST-SKU");

        String url = getBaseUrl() + "/v1/product/" + createdProduct.id();
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.DELETE, entity, Void.class);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        ResponseEntity<ErrorResponse> getResponse = restTemplate.getForEntity(url, ErrorResponse.class);
        assertEquals(HttpStatus.NOT_FOUND, getResponse.getStatusCode());
    }

    // NEGATIVE TEST CASES - CREATION
    @Test
    @DisplayName("POST /v1/product should return 400 for duplicate SKU")
    void testCreateProductWithDuplicateSku() throws JsonProcessingException {
        UserResponse user = createTestUser();
        createTestProduct(user, "DUPLICATE-SKU");

        String url = getBaseUrl() + "/v1/product";
        ProductCreateRequest duplicateSkuRequest = new ProductCreateRequest(
                "Another Product", "Description", "DUPLICATE-SKU", "Manufacturer", 30, null, null, null
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(duplicateSkuRequest), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().message().contains("already exists"));
    }

    @Test
    @DisplayName("POST /v1/product should return 400 for invalid input data")
    void testCreateProductWithInvalidData() throws JsonProcessingException {
        UserResponse user = createTestUser();
        String url = getBaseUrl() + "/v1/product";
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");

        ProductCreateRequest emptyNameRequest = new ProductCreateRequest(
                "", "Description", "EMPTY-NAME-SKU", "Manufacturer", 50, null, null, null
        );
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(emptyNameRequest), headers);
        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        ProductCreateRequest negativeQuantityRequest = new ProductCreateRequest(
                "Product", "Description", "NEGATIVE-QTY-SKU", "Manufacturer", -1, null, null, null
        );
        entity = new HttpEntity<>(objectMapper.writeValueAsString(negativeQuantityRequest), headers);
        response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        ProductCreateRequest overLimitRequest = new ProductCreateRequest(
                "Product", "Description", "OVER-LIMIT-SKU", "Manufacturer", 101, null, null, null
        );
        entity = new HttpEntity<>(objectMapper.writeValueAsString(overLimitRequest), headers);
        response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    @DisplayName("POST /v1/product should return 401 without authentication")
    void testCreateProductWithoutAuth() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/product";
        ProductCreateRequest request = new ProductCreateRequest(
                "Product", "Description", "NO-AUTH-SKU", "Manufacturer", 50, null, null, null
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    @DisplayName("POST /v1/product should return 400 with query parameters")
    void testCreateProductWithQueryParameters() throws JsonProcessingException {
        UserResponse user = createTestUser();
        String url = getBaseUrl() + "/v1/product?param=value";
        ProductCreateRequest request = new ProductCreateRequest(
                "Product", "Description", "QUERY-PARAM-SKU", "Manufacturer", 50, null, null, null
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Query parameters are not allowed"));
    }

    // NEGATIVE TEST CASES - RETRIEVAL
    @Test
    @DisplayName("GET /v1/product/{id} should return 404 for non-existent product")
    void testGetNonExistentProduct() {
        long nonExistentId = 999999L;
        String url = getBaseUrl() + "/v1/product/" + nonExistentId;

        ResponseEntity<ErrorResponse> response = restTemplate.getForEntity(url, ErrorResponse.class);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(response.getBody().message().contains("not found"));
    }

    @Test
    @DisplayName("GET /v1/product/{id} should return 400 for invalid product ID")
    void testGetProductWithInvalidId() {
        String url = getBaseUrl() + "/v1/product/-5";

        ResponseEntity<ErrorResponse> response = restTemplate.getForEntity(url, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    @DisplayName("GET /v1/product/{id} should return 400 for negative product ID")
    void testGetProductWithNegativeId() {
        String url = getBaseUrl() + "/v1/product/-1";

        ResponseEntity<ErrorResponse> response = restTemplate.getForEntity(url, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Invalid product ID"));
    }

    @Test
    @DisplayName("GET /v1/product/{id} should return 400 with Authorization header")
    void testGetProductWithAuthorizationHeader() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse product = createTestProduct(user, "AUTH-HEADER-SKU");

        String url = getBaseUrl() + "/v1/product/" + product.id();
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Bearer invalid-token");
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Authorization header is not allowed"));
    }

    @Test
    @DisplayName("GET /v1/product/{id} should return 400 with query parameters")
    void testGetProductWithQueryParameters() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse product = createTestProduct(user, "QUERY-GET-SKU");
        String url = getBaseUrl() + "/v1/product/" + product.id() + "?param=value";

        ResponseEntity<ErrorResponse> response = restTemplate.getForEntity(url, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Query parameters are not allowed"));
    }

    @Test
    @DisplayName("GET /v1/product/{id} should return 400 with request body")
    void testGetProductWithRequestBody() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse product = createTestProduct(user, "BODY-GET-SKU");

        String url = getBaseUrl() + "/v1/product/" + product.id();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{\"test\": \"value\"}", headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Request body is not allowed"));
    }

    @Test
    @DisplayName("GET /v1/product/{id}/** should return 400 for extra path segments")
    void testGetProductWithExtraPath() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse product = createTestProduct(user, "EXTRA-PATH-SKU");
        String url = getBaseUrl() + "/v1/product/" + product.id() + "/extra/path";

        ResponseEntity<ErrorResponse> response = restTemplate.getForEntity(url, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Extra path segments are not allowed"));
    }

    // NEGATIVE TEST CASES - AUTHORIZATION
    @Test
    @DisplayName("PUT /v1/product/{id} should return 403 for unauthorized user")
    void testUpdateProductUnauthorized() throws JsonProcessingException {
        UserResponse user1 = createTestUser();
        ProductResponse product = createTestProduct(user1, "UNAUTHORIZED-SKU");

        UserResponse user2 = createTestUser("cloud12@example.com", "somepassword", "UserNew", "Two");

        String url = getBaseUrl() + "/v1/product/" + product.id();
        ProductUpdateRequest updateRequest = new ProductUpdateRequest(
                "Hacked Product", "Hacked", "HACKED-SKU", "Hacker", 99, null, null, null
        );

        HttpHeaders headers = createAuthHeaders("cloud12@example.com", "somepassword");
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.PUT, entity, ErrorResponse.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertTrue(response.getBody().message().contains("only update your own products"));
    }

    @Test
    @DisplayName("POST /v1/product should enforce quantity constraints")
    void testProductQuantityConstraints() throws JsonProcessingException {
        UserResponse user = createTestUser();
        String url = getBaseUrl() + "/v1/product";
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");

        ProductCreateRequest negativeQty = new ProductCreateRequest(
                "NegQty", "Desc", "NEG-QTY", "Mfg", -1, null, null, null
        );
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(negativeQty), headers);
        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().toLowerCase().contains("quantity"));

        // Quantity above max
        ProductCreateRequest overMaxQty = new ProductCreateRequest(
                "OverMaxQty", "Desc", "OVERMAX-QTY", "Mfg", 101, null, null, null
        );
        entity = new HttpEntity<>(objectMapper.writeValueAsString(overMaxQty), headers);
        response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().toLowerCase().contains("quantity"));

        ProductCreateRequest nullQty = new ProductCreateRequest(
                "NullQty", "Desc", "NULL-QTY", "Mfg", null, null, null, null
        );
        entity = new HttpEntity<>(objectMapper.writeValueAsString(nullQty), headers);
        response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().toLowerCase().contains("quantity"));
    }


    @Test
    @DisplayName("DELETE /v1/product/{id} should return 403 for unauthorized user")
    void testDeleteProductUnauthorized() throws JsonProcessingException {
        UserResponse user1 = createTestUser();
        ProductResponse product = createTestProduct(user1, "DELETE-UNAUTHORIZED-SKU");

        UserResponse user2 = createTestUser("userNew2@gamil.com", "password123", "UserNew", "Two");

        String url = getBaseUrl() + "/v1/product/" + product.id();
        HttpHeaders headers = createAuthHeaders("userNew2@gamil.com", "password123");
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.DELETE, entity, ErrorResponse.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertTrue(Objects.requireNonNull(response.getBody()).message().contains("only delete your own products"));
    }

    // HTTP METHOD TESTS
    @Test
    @DisplayName("POST /v1/product/{id} should return 405 Method Not Allowed")
    void testProductPostOnIdNotAllowed() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse product = createTestProduct(user, "POST-405-SKU");
        String url = getBaseUrl() + "/v1/product/" + product.id();
        HttpEntity<String> entity = new HttpEntity<>(null);

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET, PUT, PATCH, DELETE", response.getHeaders().getFirst(HttpHeaders.ALLOW));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
    }

    @Test
    @DisplayName("HEAD /v1/product/{id} should return 405 Method Not Allowed")
    void testProductHeadNotAllowed() throws JsonProcessingException {
        UserResponse user = createTestUser();
        ProductResponse product = createTestProduct(user, "HEAD-405-SKU");
        String url = getBaseUrl() + "/v1/product/" + product.id();

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.HEAD, null, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET, PUT, PATCH, DELETE", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    @Test
    @DisplayName("OPTIONS /v1/product should return 405 Method Not Allowed")
    void testProductRootOptionsNotAllowed() {
        String url = getBaseUrl() + "/v1/product";

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.OPTIONS, null, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("POST", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    // INTEGRATION & DATA INTEGRITY TESTS
    @Test
    @DisplayName("Product operations should handle concurrent requests")
    void testProductConcurrentOperations() throws InterruptedException, JsonProcessingException {
        UserResponse user = createTestUser();
        int numberOfThreads = 5;
        Thread[] threads = new Thread[numberOfThreads];
        boolean[] results = new boolean[numberOfThreads];

        for (int i = 0; i < numberOfThreads; i++) {
            final int index = i;
            threads[i] = new Thread(() -> {
                try {
                    ProductResponse product = createTestProduct(user, "CONCURRENT-SKU-" + index);
                    results[index] = product != null && product.id() != null;
                } catch (Exception e) {
                    results[index] = false;
                }
            });
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        for (boolean result : results) {
            assertTrue(result, "All concurrent product creations should succeed");
        }
    }

    @Test
    @DisplayName("Product update should not modify dateAdded timestamp")
    void testProductUpdatePreservesDateAdded() throws JsonProcessingException {
        // Arrange
        UserResponse user = createTestUser();
        ProductResponse originalProduct = createTestProduct(user, "DATE-PRESERVE-SKU");
        String originalDateAdded = originalProduct.dateAdded();

        try { Thread.sleep(100); } catch (InterruptedException e) {}

        String url = getBaseUrl() + "/v1/product/" + originalProduct.id();
        ProductUpdateRequest updateRequest = new ProductUpdateRequest(
                "Updated Name", "Updated Desc", "UPDATED-DATE-SKU", "Updated Mfg", 75, null, null, null
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        restTemplate.exchange(url, HttpMethod.PUT, entity, Void.class);

        ProductResponse updatedProduct = getProductById(originalProduct.id());
        assertEquals(originalDateAdded, updatedProduct.dateAdded()); // dateAdded should not change
        assertNotEquals(originalProduct.dateLastUpdated(), updatedProduct.dateLastUpdated()); // dateLastUpdated should change
    }

    private UserResponse createTestUser() throws JsonProcessingException {
        return createTestUser(TEST_EMAIL, TEST_PASSWORD, TEST_FIRST_NAME, TEST_LAST_NAME);
    }

    private UserResponse createTestUser(String email, String password, String firstName, String lastName) throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(email, password, firstName, lastName);

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<UserResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, UserResponse.class);
        return response.getBody();
    }

    private ProductResponse createTestProduct(UserResponse user, String sku) throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/product";
        ProductCreateRequest request = new ProductCreateRequest(
                "Test Product " + sku,
                "Test Description",
                sku,
                "Test Manufacturer",
                50,
                null, null, null
        );

        HttpHeaders headers = createAuthHeaders(user.username(), TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ProductResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ProductResponse.class);
        return response.getBody();
    }

    private ProductResponse getProductById(Long productId) {
        String url = getBaseUrl() + "/v1/product/" + productId;
        ResponseEntity<ProductResponse> response = restTemplate.getForEntity(url, ProductResponse.class);
        return response.getBody();
    }

    private HttpHeaders createAuthHeaders(String username, String password) {
        String auth = username + ":" + password;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Basic " + encodedAuth);
        return headers;
    }
}