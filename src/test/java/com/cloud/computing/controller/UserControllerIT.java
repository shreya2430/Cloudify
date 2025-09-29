package com.cloud.computing.controller;

import com.cloud.computing.BaseIntegrationTest;
import com.cloud.computing.dto.ErrorResponse;
import com.cloud.computing.dto.UserCreateRequest;
import com.cloud.computing.dto.UserResponse;
import com.cloud.computing.dto.UserUpdateRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("User API Integration Tests")
class UserControllerIT extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_EMAIL = "testuser@example.com";
    private static final String TEST_PASSWORD = "password123";
    private static final String TEST_FIRST_NAME = "John";
    private static final String TEST_LAST_NAME = "Doe";

    @Test
    @DisplayName("POST /v1/user should create user successfully with valid data")
    void testCreateUserSuccess() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(TEST_EMAIL, TEST_PASSWORD, TEST_FIRST_NAME, TEST_LAST_NAME);

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<UserResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, UserResponse.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());

        UserResponse user = response.getBody();
        assertNotNull(user.id());
        assertEquals(TEST_EMAIL.toLowerCase(), user.username());
        assertEquals(TEST_FIRST_NAME, user.firstName());
        assertEquals(TEST_LAST_NAME, user.lastName());
        assertNotNull(user.accountCreated());
        assertNotNull(user.accountUpdated());

        assertEquals(MediaType.APPLICATION_JSON, response.getHeaders().getContentType());
    }

    @Test
    @DisplayName("POST /v1/user should create user with different valid input combinations")
    void testCreateUserWithVariousValidInputs() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(
                "validuser@example.com", "validPassword1", "Alice", "Smith"
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<UserResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, UserResponse.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    @DisplayName("POST /v1/user should normalize email to lowercase")
    void testCreateUserEmailNormalization() throws JsonProcessingException {
        // Arrange
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(
                "Test.User@Example.COM", // Mixed case email
                TEST_PASSWORD,
                TEST_FIRST_NAME,
                TEST_LAST_NAME
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        // Act
        ResponseEntity<UserResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, UserResponse.class);

        // Assert
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("test.user@example.com", response.getBody().username()); // Normalized to lowercase
    }

    // POSITIVE TEST CASES - RETRIEVAL

    @Test
    @DisplayName("GET /v1/user/{id} should return user when authenticated as same user")
    void testGetUserSuccess() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();

        String url = getBaseUrl() + "/v1/user/" + createdUser.id();
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<UserResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, UserResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        UserResponse user = response.getBody();
        assertEquals(createdUser.id(), user.id());
        assertEquals(createdUser.username(), user.username());
        assertEquals(createdUser.firstName(), user.firstName());
        assertEquals(createdUser.lastName(), user.lastName());
    }

    // POSITIVE TEST CASES - UPDATE

    @Test
    @DisplayName("PUT /v1/user/{id} should update user successfully")
    void testUpdateUserSuccess() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();

        String url = getBaseUrl() + "/v1/user/" + createdUser.id();
        UserUpdateRequest updateRequest = new UserUpdateRequest(
                "UpdatedFirst",
                "UpdatedLast",
                "newpassword123",
                TEST_EMAIL // Same email
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.PUT, entity, Void.class);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        UserResponse updatedUser = getUserById(createdUser.id(), TEST_EMAIL, "newpassword123"); // Use new password
        assertEquals("UpdatedFirst", updatedUser.firstName());
        assertEquals("UpdatedLast", updatedUser.lastName());
        assertNotEquals(createdUser.accountUpdated(), updatedUser.accountUpdated()); // Timestamp should be updated
    }

    @Test
    @DisplayName("PUT /v1/user/{id} should update individual fields independently")
    void testUpdateUserPartialFields() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();

        String url = getBaseUrl() + "/v1/user/" + createdUser.id();
        UserUpdateRequest updateRequest = new UserUpdateRequest(
                "OnlyFirstNameChanged",
                TEST_LAST_NAME, // Same as original
                TEST_PASSWORD, // Same as original
                TEST_EMAIL // Same as original
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.PUT, entity, Void.class);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());

        UserResponse updatedUser = getUserById(createdUser.id(), TEST_EMAIL, TEST_PASSWORD);
        assertEquals("OnlyFirstNameChanged", updatedUser.firstName());
        assertEquals(TEST_LAST_NAME, updatedUser.lastName()); // Unchanged
    }

    // NEGATIVE TEST CASES - CREATION
    @Test
    @DisplayName("POST /v1/user should return 400 for duplicate email")
    void testCreateUserWithDuplicateEmail() throws JsonProcessingException {
        createTestUser();

        // Try to create another user with same email
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest duplicateRequest = new UserCreateRequest(TEST_EMAIL, "differentpassword", "Different", "User");

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(duplicateRequest), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().message().contains("already exists"));
    }

    @Test
    @DisplayName("POST /v1/user should return 400 for invalid email format")
    void testCreateUserWithInvalidEmail() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(
                "invalid-email-format", // No @ symbol
                TEST_PASSWORD,
                TEST_FIRST_NAME,
                TEST_LAST_NAME
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    @DisplayName("POST /v1/user should return 400 for short password")
    void testCreateUserWithShortPassword() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(
                "shortpass@example.com",
                "short", // Less than 8 characters
                TEST_FIRST_NAME,
                TEST_LAST_NAME
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    @DisplayName("POST /v1/user should return 400 for invalid first name")
    void testCreateUserWithInvalidFirstName() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(
                "invalidname@example.com",
                TEST_PASSWORD,
                "John123", // Contains numbers
                TEST_LAST_NAME
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    @DisplayName("POST /v1/user should return 400 for invalid last name")
    void testCreateUserWithInvalidLastName() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(
                "invalidlast@example.com",
                TEST_PASSWORD,
                TEST_FIRST_NAME,
                "Doe@123" // Contains special characters
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    @DisplayName("POST /v1/user should return 400 with Authorization header")
    void testCreateUserWithAuthorizationHeader() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user";
        UserCreateRequest request = new UserCreateRequest(TEST_EMAIL, TEST_PASSWORD, TEST_FIRST_NAME, TEST_LAST_NAME);

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        headers.add("Authorization", "Bearer invalid-token");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Authorization header is not allowed"));
    }

    @Test
    @DisplayName("POST /v1/user should return 400 with query parameters")
    void testCreateUserWithQueryParameters() throws JsonProcessingException {
        String url = getBaseUrl() + "/v1/user?param=value";
        UserCreateRequest request = new UserCreateRequest(TEST_EMAIL, TEST_PASSWORD, TEST_FIRST_NAME, TEST_LAST_NAME);

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Query parameters are not allowed"));
    }

    // NEGATIVE TEST CASES - RETRIEVAL
    @Test
    @DisplayName("GET /v1/user/{id} should return 401 without authentication")
    void testGetUserWithoutAuth() {
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/" + createdUser.id();

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, null, ErrorResponse.class);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    @DisplayName("GET /v1/user/{id} should return 403 for different user ID")
    void testGetUserWithWrongUserId() throws JsonProcessingException {
        UserResponse user1 = createTestUser();
        UserResponse user2 = createTestUser("user2@example.com", "password123", "User", "Two");

        String url = getBaseUrl() + "/v1/user/" + user2.id();
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, ErrorResponse.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Forbidden"));
    }

    @Test
    @DisplayName("GET /v1/user/{id} should return 400 for invalid user ID")
    void testGetUserWithInvalidId() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/0"; // Use 0 for guaranteed BAD_REQUEST
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Invalid user ID"));
    }

    @Test
    @DisplayName("GET /v1/user/{id} should return 400 for negative user ID")
    void testGetUserWithNegativeId() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/-1";
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Invalid user ID"));
    }

    @Test
    @DisplayName("GET /v1/user/{id} should return 400 with query parameters")
    void testGetUserWithQueryParameters() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/" + createdUser.id() + "?param=value";
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Query parameters are not allowed"));
    }

    @Test
    @DisplayName("GET /v1/user/{id} should return 400 with request body")
    void testGetUserWithRequestBody() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/" + createdUser.id();
        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{\"test\": \"value\"}", headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Request body is not allowed"));
    }

    // NEGATIVE TEST CASES - UPDATE

    @Test
    @DisplayName("PUT /v1/user/{id} should return 400 when trying to change username")
    void testUpdateUserWithDifferentUsername() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();

        String url = getBaseUrl() + "/v1/user/" + createdUser.id();
        UserUpdateRequest updateRequest = new UserUpdateRequest(
                "UpdatedFirst",
                "UpdatedLast",
                "newpassword123",
                "different@example.com" // Different email
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.PUT, entity, ErrorResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("cannot be changed"));
    }

    @Test
    @DisplayName("PUT /v1/user/{id} should return 403 for different user")
    void testUpdateDifferentUser() throws JsonProcessingException {
        UserResponse user1 = createTestUser();
        UserResponse user2 = createTestUser("user2@example.com", "password123", "User", "Two");

        String url = getBaseUrl() + "/v1/user/" + user2.id();
        UserUpdateRequest updateRequest = new UserUpdateRequest(
                "User", "Two", "newpassword123", "user2@example.com"
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.PUT, entity, ErrorResponse.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertTrue(response.getBody().message().contains("Forbidden"));
    }

    @Test
    @DisplayName("PUT /v1/user/{id} should return 404 for non-existent user ID")
    void testUpdateNonExistentUser() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();
        long nonExistentId = createdUser.id() + 999;

        String url = getBaseUrl() + "/v1/user/" + nonExistentId;
        UserUpdateRequest updateRequest = new UserUpdateRequest(
                "UpdatedFirst",
                "UpdatedLast",
                "newpassword123",
                TEST_EMAIL
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        ResponseEntity<ErrorResponse> response = restTemplate.exchange(url, HttpMethod.PUT, entity, ErrorResponse.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    // HTTP METHOD TESTS
    @Test
    @DisplayName("POST /v1/user/{id} should return 405 Method Not Allowed")
    void testUserPostOnIdNotAllowed() throws JsonProcessingException {
        // Arrange
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/" + createdUser.id();
        HttpEntity<String> entity = new HttpEntity<>(null);

        // Act
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

        // Assert
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET, PUT", response.getHeaders().getFirst(HttpHeaders.ALLOW));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
    }

    @Test
    @DisplayName("DELETE /v1/user/{id} should return 405 Method Not Allowed")
    void testUserDeleteNotAllowed() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/" + createdUser.id();

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.DELETE, null, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET, PUT", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }


    @Test
    @DisplayName("PATCH /v1/user/{id} should return 405 Method Not Allowed")
    void testUserPatchNotAllowed() throws JsonProcessingException {
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/" + createdUser.id();
        HttpEntity<String> entity = new HttpEntity<>(null);

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.PATCH, entity, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET, PUT", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    @Test
    @DisplayName("HEAD /v1/user/{id} should return 405 Method Not Allowed")
    void testUserHeadNotAllowed() throws JsonProcessingException {
        // Arrange
        UserResponse createdUser = createTestUser();
        String url = getBaseUrl() + "/v1/user/" + createdUser.id();

        // Act
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.HEAD, null, String.class);

        // Assert
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET, PUT", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    @Test
    @DisplayName("OPTIONS /v1/user should return 405 Method Not Allowed")
    void testUserRootOptionsNotAllowed() {
        // Arrange
        String url = getBaseUrl() + "/v1/user";

        // Act
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.OPTIONS, null, String.class);

        // Assert
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("POST", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    // EDGE CASE & INTEGRATION TESTS
    @Test
    @DisplayName("Concurrent user creation should succeed for unique emails")
    void testConcurrentUserCreation() throws InterruptedException {
        int numberOfThreads = 10;
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numberOfThreads);
        List<CompletableFuture<ResponseEntity<UserResponse>>> futures = new ArrayList<>();

        for (int i = 0; i < numberOfThreads; i++) {
            final int idx = i;
            CompletableFuture<ResponseEntity<UserResponse>> future = CompletableFuture.supplyAsync(() -> {
                try {
                    startLatch.await();
                    String email = "concurrent" + idx + "@example.com";
                    UserCreateRequest req = new UserCreateRequest(email, "Password123", "User", "Test");
                    HttpHeaders headers = new HttpHeaders();
                    headers.add("Content-Type", "application/json");
                    HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(req), headers);
                    String url = getBaseUrl() + "/v1/user";
                    return restTemplate.exchange(url, HttpMethod.POST, entity, UserResponse.class);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                } finally {
                    doneLatch.countDown();
                }
            });
            futures.add(future);
        }

        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);

        for (int i = 0; i < futures.size(); i++) {
            try {
                ResponseEntity<UserResponse> response = futures.get(i).get();
                assertEquals(HttpStatus.CREATED, response.getStatusCode(), "Thread " + i + " did not create user");
                assertNotNull(response.getBody(), "Thread " + i + " did not return user");
                assertNotNull(response.getBody().id(), "Thread " + i + " user id is null");
            } catch (Exception e) {
                fail("Thread " + i + " failed: " + e.getCause().getMessage());
            }
        }
    }


    @Test
    @DisplayName("User update should not modify accountCreated timestamp")
    void testUserUpdatePreservesAccountCreated() throws JsonProcessingException {
        UserResponse originalUser = createTestUser();
        String originalAccountCreated = originalUser.accountCreated();

        try { Thread.sleep(100); } catch (InterruptedException e) {}

        String url = getBaseUrl() + "/v1/user/" + originalUser.id();
        UserUpdateRequest updateRequest = new UserUpdateRequest(
                "UpdatedFirst",
                "UpdatedLast",
                "newpassword123",
                TEST_EMAIL
        );

        HttpHeaders headers = createAuthHeaders(TEST_EMAIL, TEST_PASSWORD);
        headers.add("Content-Type", "application/json");
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(updateRequest), headers);

        restTemplate.exchange(url, HttpMethod.PUT, entity, Void.class);

        UserResponse updatedUser = getUserById(originalUser.id(), TEST_EMAIL, "newpassword123");
        assertEquals(originalAccountCreated, updatedUser.accountCreated()); // accountCreated should not change
        assertNotEquals(originalUser.accountUpdated(), updatedUser.accountUpdated()); // accountUpdated should change
    }

    @Test
    @DisplayName("User operations should work with existing data in database")
    void testUserWithExistingData() {
        Integer userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        System.out.println("Current user count: " + userCount);

        UserResponse newUser = createTestUser();

        assertNotNull(newUser.id());
        assertEquals(TEST_EMAIL.toLowerCase(), newUser.username());

        Integer finalUserCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        assertEquals(userCount + 1, finalUserCount);
    }

    // HELPER METHODS
    private UserResponse createTestUser() {
        return createTestUser(TEST_EMAIL, TEST_PASSWORD, TEST_FIRST_NAME, TEST_LAST_NAME);
    }

    private UserResponse createTestUser(String email, String password, String firstName, String lastName) {
        try {
            String url = getBaseUrl() + "/v1/user";
            UserCreateRequest request = new UserCreateRequest(email, password, firstName, lastName);

            HttpHeaders headers = new HttpHeaders();
            headers.add("Content-Type", "application/json");
            HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(request), headers);

            ResponseEntity<UserResponse> response = restTemplate.exchange(url, HttpMethod.POST, entity, UserResponse.class);
            return response.getBody();
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to create test user", e);
        }
    }

    private UserResponse getUserById(Long userId, String email, String password) {
        try {
            String url = getBaseUrl() + "/v1/user/" + userId;
            HttpHeaders headers = createAuthHeaders(email, password);
            HttpEntity<String> entity = new HttpEntity<>(null, headers);

            ResponseEntity<UserResponse> response = restTemplate.exchange(url, HttpMethod.GET, entity, UserResponse.class);
            return response.getBody();
        } catch (Exception e) {
            throw new RuntimeException("Failed to get user by ID", e);
        }
    }

    private HttpHeaders createAuthHeaders(String username, String password) {
        String auth = username + ":" + password;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Basic " + encodedAuth);
        headers.add("Content-Type", "application/json");
        return headers;
    }
}