package com.cloud.computing.controller;

import com.cloud.computing.config.UserPrincipal;
import com.cloud.computing.dto.ErrorResponse;
import com.cloud.computing.dto.UserCreateRequest;
import com.cloud.computing.dto.UserResponse;
import com.cloud.computing.dto.UserUpdateRequest;
import com.cloud.computing.exception.UserAlreadyExistsException;
import com.cloud.computing.exception.UserNotFoundException;
import com.cloud.computing.exception.UsernameChangeNotAllowedException;
import com.cloud.computing.service.MetricsService;
import com.cloud.computing.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/v1/user")
public class UserController {

    private static final Logger logger = LoggerFactory.getLogger(UserController.class);
    private final UserService userService;
    private final MetricsService metricsService;

    public UserController(UserService userService, MetricsService metricsService) {
        this.userService = userService;
        this.metricsService = metricsService;
    }

    private static HttpHeaders allowForUserId() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.ALLOW, "GET, PUT");
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }

    private static HttpHeaders allowForUserRoot() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.ALLOW, "POST");
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }

    private boolean hasRequestBody(HttpServletRequest request) {
        String contentLength = request.getHeader("Content-Length");
        String transferEncoding = request.getHeader("Transfer-Encoding");
        return (StringUtils.hasText(contentLength) && !"0".equals(contentLength)) ||
                (StringUtils.hasText(transferEncoding) && transferEncoding.toLowerCase().contains("chunked"));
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
    public ResponseEntity<?> createUser(@Valid @RequestBody UserCreateRequest user,
                                        HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/user";
        String method = "POST";

        logger.info("POST request received at {}", endpoint);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            // Reject Authorization header on public endpoint
            String authz = request.getHeader("Authorization");
            if (authz != null && !authz.isBlank()) {
                logger.warn("Authorization header provided on public endpoint: {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Authorization header is not allowed for this public endpoint",
                        request.getRequestURI());
            }

            if (user == null) {
                logger.warn("Empty request body received at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Request body cannot be empty", request.getRequestURI());
            }

            if (!request.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            UserResponse createdUser = userService.createUser(user);
            logger.info("User created successfully with ID: {}", createdUser.id());
            return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);

        } catch (UserAlreadyExistsException e) {
            logger.error("User creation failed: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during user creation: ", e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("POST {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    @GetMapping(value = "/{userId}", produces = "application/json")
    public ResponseEntity<?> get(@PathVariable long userId,
                                 Authentication auth,
                                 HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/user/{userId}";
        String method = "GET";

        logger.info("GET request received at {} for userId: {}", endpoint, userId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (userId <= 0) {
                logger.warn("Invalid user ID provided: {}", userId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid user ID", request.getRequestURI());
            }

            if (!request.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            if (hasRequestBody(request)) {
                logger.warn("Request body provided in GET request at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Request body is not allowed for GET requests", request.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            if (principal.id() != userId) {
                logger.warn("Forbidden access attempt: user {} tried to access user {}", principal.id(), userId);
                return createErrorResponse(HttpStatus.FORBIDDEN,
                        "Forbidden: access denied", request.getRequestURI());
            }

            UserResponse user = userService.getUserById(userId);
            logger.info("User retrieved successfully: {}", userId);
            return ResponseEntity.ok(user);

        } catch (UserNotFoundException e) {
            logger.error("User not found: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during user retrieval: ", e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("GET {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    @PutMapping(value = "/{userId}", consumes = "application/json")
    public ResponseEntity<?> update(@PathVariable long userId,
                                    @Valid @RequestBody UserUpdateRequest req,
                                    Authentication auth,
                                    HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/user/{userId}";
        String method = "PUT";

        logger.info("PUT request received at {} for userId: {}", endpoint, userId);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            if (userId <= 0) {
                logger.warn("Invalid user ID provided: {}", userId);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Invalid user ID", request.getRequestURI());
            }

            if (!request.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Query parameters are not allowed for this endpoint", request.getRequestURI());
            }

            var principal = (UserPrincipal) auth.getPrincipal();
            if (principal.id() != userId) {
                logger.warn("Forbidden access attempt: user {} tried to update user {}", principal.id(), userId);
                return createErrorResponse(HttpStatus.FORBIDDEN,
                        "Forbidden: access denied", request.getRequestURI());
            }

            userService.updateUser(req, userId);
            logger.info("User updated successfully: {}", userId);
            return ResponseEntity.noContent().build();

        } catch (UserNotFoundException e) {
            logger.error("User not found: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UsernameChangeNotAllowedException e) {
            logger.error("Username change not allowed: {}", e.getMessage(), e);
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during user update: ", e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("PUT {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    /**
     * Verify user email with token
     * GET /v1/user/verify?email=xxx&token=xxx
     */
    @GetMapping("/verify")
    public ResponseEntity<?> verifyEmail(@RequestParam String email,
                                         @RequestParam String token,
                                         HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/v1/user/verify";
        String method = "GET";

        logger.info("GET request received at {} for email: {}", endpoint, email);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            // Reject Authorization header on public endpoint
//            String authz = request.getHeader("Authorization");
//            if (authz != null && !authz.isBlank()) {
//                logger.warn("Authorization header provided on public endpoint: {}", endpoint);
//                return createErrorResponse(HttpStatus.BAD_REQUEST,
//                        "Authorization header is not allowed for this public endpoint",
//                        request.getRequestURI());
//            }

            // Validate input
            if (email == null || email.isBlank()) {
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Email parameter is required", request.getRequestURI());
            }

            if (token == null || token.isBlank()) {
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Token parameter is required", request.getRequestURI());
            }

            if (hasRequestBody(request)) {
                logger.warn("Request body provided in GET request at {}", endpoint);
                return createErrorResponse(HttpStatus.BAD_REQUEST,
                        "Request body is not allowed for GET requests", request.getRequestURI());
            }

            // Verify email
            userService.verifyEmail(email, token);
            logger.info("Email verified successfully: {}", email);

            return ResponseEntity.ok(Map.of("message", "Email verified successfully"));

        } catch (UserNotFoundException e) {
            logger.error("User not found during verification: {}", e.getMessage());
            return createErrorResponse(HttpStatus.NOT_FOUND,
                    "User not found", request.getRequestURI());
        } catch (IllegalArgumentException e) {
            logger.error("Email verification failed: {}", e.getMessage());
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    e.getMessage(), request.getRequestURI());
        } catch (Exception e) {
            logger.error("Service unavailable during email verification: ", e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("GET {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    /* ---------- Wrong methods → 405 (no body) ---------- */

    // POST/PATCH/DELETE on /v1/user/{id} are not supported -> 405
    @PostMapping("/{userId}")
    public ResponseEntity<Void> postNotAllowedOnUserId(@PathVariable long userId) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForUserId())
                .build();
    }

    @PatchMapping("/{userId}")
    public ResponseEntity<Void> patchNotAllowedOnUserId(@PathVariable long userId) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForUserId())
                .build();
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> deleteNotAllowedOnUserId(@PathVariable long userId) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForUserId())
                .build();
    }

    // HEAD/OPTIONS on /v1/user/{id} -> 405 with Allow
    @RequestMapping(value = "/{userId}", method = {RequestMethod.HEAD, RequestMethod.OPTIONS})
    public ResponseEntity<Void> userIdHeadOptions(@PathVariable long userId) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForUserId())
                .build();
    }

    // HEAD/OPTIONS on /v1/user -> 405 with Allow
    @RequestMapping(method = {RequestMethod.HEAD, RequestMethod.OPTIONS})
    public ResponseEntity<Void> userRootHeadOptions() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowForUserRoot())
                .build();
    }
}