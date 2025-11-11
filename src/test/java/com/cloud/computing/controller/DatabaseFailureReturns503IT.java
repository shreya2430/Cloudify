package com.cloud.computing.controller;

import com.cloud.computing.config.TestMetricsConfig;
import com.cloud.computing.config.TestSnsConfig;
import com.cloud.computing.dto.UserCreateRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "classpath:application.properties")
@Import({TestMetricsConfig.class, TestSnsConfig.class})
class DatabaseFailureReturns503IT {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @AfterEach
    void cleanup() throws Exception {
        // Always ensure database is running after each test
        ensureDatabaseRunning();
    }

    @Test
    void testHealthzReturns503WhenDatabaseDown() throws Exception {
        pauseDatabase();
        Thread.sleep(3000);

        ResponseEntity<Void> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/healthz",
                Void.class
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());

        unpauseDatabase();
        Thread.sleep(3000);

        // Verify recovery
        ResponseEntity<Void> recoveryResponse = restTemplate.getForEntity(
                "http://localhost:" + port + "/healthz",
                Void.class
        );
        assertEquals(HttpStatus.OK, recoveryResponse.getStatusCode());
    }

    @Test
    void testUserCreateReturns503WhenDatabaseDown() throws Exception {
        UserCreateRequest userRequest = new UserCreateRequest(
                "test@example.com",
                "Password123!",
                "Test",
                "User"
        );

        pauseDatabase();
        Thread.sleep(3000);

        ResponseEntity<Void> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/v1/user",
                userRequest,
                Void.class
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());

        unpauseDatabase();
        Thread.sleep(3000);
    }

    @Test
    void testProductGetReturns503WhenDatabaseDown() throws Exception {
        pauseDatabase();
        Thread.sleep(3000);

        ResponseEntity<Void> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/v1/product/1",
                Void.class
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());

        unpauseDatabase();
        Thread.sleep(3000);
    }

    @Test
    void testAuthenticatedEndpointReturns503WhenDatabaseDown() throws Exception {
        pauseDatabase();
        Thread.sleep(3000);

        // Any authenticated endpoint will fail during authentication
        ResponseEntity<Void> response = restTemplate
                .withBasicAuth("test@example.com", "password")
                .getForEntity("http://localhost:" + port + "/v1/user/1", Void.class);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());

        unpauseDatabase();
        Thread.sleep(3000);
    }

    // Helper methods
    private void pauseDatabase() throws Exception {
        executeCommand("docker pause $(docker ps -q -f ancestor=postgres:14)");
        System.out.println("✓ Database paused");
    }

    private void unpauseDatabase() throws Exception {
        executeCommand("docker unpause $(docker ps -qa -f ancestor=postgres:14)");
        System.out.println("✓ Database unpaused");
    }

    private void ensureDatabaseRunning() throws Exception {
        try {
            unpauseDatabase();
            Thread.sleep(2000);
        } catch (Exception e) {
            // Already running
        }
    }

    private void executeCommand(String command) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("sh", "-c", command);
        pb.redirectErrorStream(true);
        Process process = pb.start();

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream())
        );
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println(line);
        }

        process.waitFor();
    }
}