package com.cloud.computing.controller;

import com.cloud.computing.BaseIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Health Check Basic Tests")
class HealthzControllerIT extends BaseIntegrationTest{

    @Test
    @DisplayName("GET /healthz should return 200 and insert record into real database")
    void testHealthzSuccess() {
        String url = getBaseUrl() + "/healthz";
        int initialCount = getInitialHealthCheckCount();

        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNull(response.getBody());

        HttpHeaders headers = response.getHeaders();
        assertEquals("no-cache, no-store, must-revalidate", headers.getFirst(HttpHeaders.CACHE_CONTROL));
        assertEquals("no-cache", headers.getFirst(HttpHeaders.PRAGMA));
        assertEquals("nosniff", headers.getFirst("X-Content-Type-Options"));

        int finalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
        assertEquals(initialCount + 1, finalCount,
                "Health check should insert exactly one record into real database");

        Boolean hasRecentRecord = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) > 0 FROM health_checks WHERE check_datetime >= NOW() - INTERVAL '10 seconds'",
                Boolean.class
        );
        assertTrue(hasRecentRecord, "Should have a health check record with recent timestamp");
    }

    // NEGATIVE TEST CASES - BAD REQUEST (400)
    @Test
    @DisplayName("GET /healthz should return 400 when Authorization header is present")
    void testHealthzWithAuthorizationHeader() {
        String url = getBaseUrl() + "/healthz";
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Bearer invalid-token");
        HttpEntity<String> entity = new HttpEntity<>(null, headers);
        int initialCount = getInitialHealthCheckCount();

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNull(response.getBody());

        HttpHeaders responseHeaders = response.getHeaders();
        assertEquals("no-cache, no-store, must-revalidate", responseHeaders.getFirst(HttpHeaders.CACHE_CONTROL));

        int finalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
        assertEquals(initialCount, finalCount, "No database record should be inserted on error");
    }

    @Test
    @DisplayName("GET /healthz should return 400 when query parameters are present")
    void testHealthzWithQueryParameters() {
        String url = getBaseUrl() + "/healthz?test=value";
        int initialCount = getInitialHealthCheckCount();

        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNull(response.getBody());

        int finalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
        assertEquals(initialCount, finalCount);
    }

    @Test
    @DisplayName("GET /healthz should return 400 when request body is present")
    void testHealthzWithRequestBody() {
        String url = getBaseUrl() + "/healthz";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{\"test\": \"value\"}", headers);
        int initialCount = getInitialHealthCheckCount();

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNull(response.getBody());

        int finalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
        assertEquals(initialCount, finalCount);
    }

    @Test
    @DisplayName("GET /healthz/** should return 400 for extra path segments")
    void testHealthzWithExtraPath() {
        String url = getBaseUrl() + "/healthz/extra/path";
        int initialCount = getInitialHealthCheckCount();

        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNull(response.getBody());

        int finalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
        assertEquals(initialCount, finalCount);
    }

    // HTTP METHOD TESTS - METHOD NOT ALLOWED (405)
    @Test
    @DisplayName("POST /healthz should return 405 Method Not Allowed")
    void testHealthzPostNotAllowed() {
        String url = getBaseUrl() + "/healthz";
        HttpEntity<String> entity = new HttpEntity<>(null);
        int initialCount = getInitialHealthCheckCount();

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertNull(response.getBody());

        assertEquals("GET", response.getHeaders().getFirst(HttpHeaders.ALLOW));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));

        int finalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
        assertEquals(initialCount, finalCount);
    }

    @Test
    @DisplayName("PUT /healthz should return 405 Method Not Allowed")
    void testHealthzPutNotAllowed() {
        String url = getBaseUrl() + "/healthz";
        HttpEntity<String> entity = new HttpEntity<>(null);

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.PUT, entity, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    @Test
    @DisplayName("DELETE /healthz should return 405 Method Not Allowed")
    void testHealthzDeleteNotAllowed() {
        String url = getBaseUrl() + "/healthz";

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.DELETE, null, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    @Test
    @DisplayName("PATCH /healthz should return 405 Method Not Allowed")
    void testHealthzPatchNotAllowed() {
        String url = getBaseUrl() + "/healthz";
        HttpEntity<String> entity = new HttpEntity<>(null);

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.PATCH, entity, String.class);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertEquals("GET", response.getHeaders().getFirst(HttpHeaders.ALLOW));
    }

    // EDGE CASE TESTS
    @Test
    @DisplayName("GET /healthz should handle multiple query parameters")
    void testHealthzWithMultipleQueryParameters() {
        String url = getBaseUrl() + "/healthz?param1=value1&param2=value2";

        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    @DisplayName("GET /healthz should allow empty Authorization header")
    void testHealthzWithEmptyAuthorizationHeader() {
        String url = getBaseUrl() + "/healthz";
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "");
        HttpEntity<String> entity = new HttpEntity<>(null, headers);

        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

        assertEquals(HttpStatus.OK, response.getStatusCode()); // Empty header should be allowed
    }

    // PERFORMANCE & DATABASE INTEGRATION TESTS
    @Test
    @DisplayName("GET /healthz response time should be reasonable")
    void testHealthzPerformance() {
        String url = getBaseUrl() + "/healthz";
        long startTime = System.currentTimeMillis();

        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
        long endTime = System.currentTimeMillis();
        long responseTime = endTime - startTime;

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(responseTime < 2000, "Response time should be less than 2 seconds, was: " + responseTime + "ms");
    }

    @Test
    @DisplayName("Multiple health check calls should insert multiple records")
    void testMultipleHealthCheckCalls() {
        String url = getBaseUrl() + "/healthz";
        int initialCount = getInitialHealthCheckCount();

        for (int i = 0; i < 3; i++) {
            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            assertEquals(HttpStatus.OK, response.getStatusCode());
        }

        int finalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
        assertEquals(initialCount + 3, finalCount, "Should have 3 new health check records");
    }

    @Test
    @DisplayName("Health check should work even with existing data in database")
    void testHealthzWithExistingData() {
        String url = getBaseUrl() + "/healthz";

        Integer userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        Integer productCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products", Integer.class);

        System.out.println("Current database state - Users: " + userCount + ", Products: " + productCount);

        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }
}