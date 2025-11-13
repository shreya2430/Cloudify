package com.cloud.computing;

import com.cloud.computing.config.TestMetricsConfig;
import com.cloud.computing.config.TestSnsConfig;
import com.cloud.computing.entity.User;
import com.cloud.computing.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "classpath:application.properties")
@Import({TestMetricsConfig.class, TestSnsConfig.class})
public abstract class BaseIntegrationTest {

    @Autowired
    protected TestRestTemplate restTemplate;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @LocalServerPort
    protected int port;

    private Instant testStartTime;

    @Autowired
    protected UserRepository userRepository;


    @BeforeEach
    void setUp() {
        testStartTime = Instant.now();
    }

    /**
     * Clean up test data after each test
     */
    @AfterEach
    void tearDown() {
        try {
            // Clean up health check records created during this test
            int deleted = jdbcTemplate.update(
                    "DELETE FROM health_checks WHERE check_datetime >= ?",
                    java.sql.Timestamp.from(testStartTime)
            );

            if (deleted > 0) {
                System.out.println("Cleaned up " + deleted + " test health check records");
            }

            // Clean up test users - be more specific about test users
            int usersDeleted = jdbcTemplate.update(
                    "DELETE FROM users WHERE username LIKE '%@example.com'"
            );

            if (usersDeleted > 0) {
                System.out.println("Cleaned up " + usersDeleted + " test users");
            }

        } catch (Exception e) {
            System.err.println("WARNING: Failed to clean up test data: " + e.getMessage());
        }
    }


    protected void verifyTestUser(String email) {
        User user = userRepository.findByUsernameIgnoreCase(email)
                .orElseThrow(() -> new RuntimeException("User not found for verification"));
        user.setEmailVerified(true);
        userRepository.save(user);
    }

    /**
     * Get base URL for the running test server
     */
    protected String getBaseUrl() {
        return "http://localhost:" + port;
    }

    /**
     * Get initial count from health_checks table for verification
     */
    protected int getInitialHealthCheckCount() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM health_checks", Integer.class);
    }

    /**
     * Verify database connectivity before running tests
     */
    @BeforeEach
    void verifyDatabaseConnection() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            System.out.println("✓ Database connection verified for test");
        } catch (Exception e) {
            throw new RuntimeException("Database connection failed for test: " + e.getMessage(), e);
        }
    }
}