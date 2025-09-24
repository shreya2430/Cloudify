package com.cloud.computing.controller;

import com.cloud.computing.config.UserPrincipal;
import com.cloud.computing.dto.ErrorResponse;
import com.cloud.computing.dto.UserCreateRequest;
import com.cloud.computing.dto.UserResponse;
import com.cloud.computing.dto.UserUpdateRequest;
import com.cloud.computing.exception.UserAlreadyExistsException;
import com.cloud.computing.exception.UserNotFoundException;
import com.cloud.computing.exception.UsernameChangeNotAllowedException;
import com.cloud.computing.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/v1/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping(consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> createUser(@Valid @RequestBody(required = true) UserCreateRequest user,
                                        HttpServletRequest request) {
        if (user == null) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Request body cannot be empty", request.getRequestURI());
        }

        if (!request.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        try {
            UserResponse createdUser = userService.createUser(user);
            return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);
        } catch (UserAlreadyExistsException e) {
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
        }
    }

    @GetMapping(value = "/{userId}", produces = "application/json")
    public ResponseEntity<?> get(@PathVariable long userId,
                                 Authentication auth,
                                 HttpServletRequest request) {

        if (userId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid user ID", request.getRequestURI());
        }

        // Check for unexpected query parameters
        if (!request.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        // Check for request body (should not exist for GET)
        if (hasRequestBody(request)) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Request body is not allowed for GET requests", request.getRequestURI());
        }

        // Check authorization first - user can only access their own data
        var principal = (UserPrincipal) auth.getPrincipal();
        if (principal.id() != userId) {
            return createErrorResponse(HttpStatus.FORBIDDEN,
                    "Forbidden: access denied", request.getRequestURI());
        }

        try {
            UserResponse user = userService.getUserById(userId);
            return ResponseEntity.ok(user);
        } catch (UserNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        }
    }

    @PutMapping(value = "/{userId}", consumes = "application/json")
    public ResponseEntity<?> update(@PathVariable long userId,
                                    @Valid @RequestBody UserUpdateRequest req,
                                    Authentication auth,
                                    HttpServletRequest request) {

        // Path variable validation
        if (userId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid user ID", request.getRequestURI());
        }

        // Check for unexpected query parameters
        if (!request.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        // Check authorization first - user can only update their own data
        var principal = (UserPrincipal) auth.getPrincipal();
        if (principal.id() != userId) {
            return createErrorResponse(HttpStatus.FORBIDDEN,
                    "Forbidden: access denied", request.getRequestURI());
        }

        try {
            userService.updateUser(req, userId);
            return ResponseEntity.noContent().build();
        } catch (UserNotFoundException e) {
            return createErrorResponse(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
        } catch (UsernameChangeNotAllowedException e) {
            return createErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
        }
    }

    // Block HEAD requests
    @RequestMapping(value = "/{userId}", method = RequestMethod.HEAD)
    public ResponseEntity<?> handleHead(@PathVariable long userId, HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "HEAD method is not allowed", request.getRequestURI());
    }

    // Block OPTIONS requests
    @RequestMapping(value = "/{userId}", method = RequestMethod.OPTIONS)
    public ResponseEntity<?> handleOptions(@PathVariable long userId, HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "OPTIONS method is not allowed", request.getRequestURI());
    }

    // Block HEAD requests for POST endpoint
    @RequestMapping(method = RequestMethod.HEAD)
    public ResponseEntity<?> handleHeadPost(HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "HEAD method is not allowed", request.getRequestURI());
    }

    // Block OPTIONS requests for POST endpoint
    @RequestMapping(method = RequestMethod.OPTIONS)
    public ResponseEntity<?> handleOptionsPost(HttpServletRequest request) {
        return createErrorResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "OPTIONS method is not allowed", request.getRequestURI());
    }

    /**
     * Helper method to check if request has a body
     */
    private boolean hasRequestBody(HttpServletRequest request) {
        String contentLength = request.getHeader("Content-Length");
        String transferEncoding = request.getHeader("Transfer-Encoding");

        return (StringUtils.hasText(contentLength) && !contentLength.equals("0")) ||
                (StringUtils.hasText(transferEncoding) && transferEncoding.toLowerCase().contains("chunked"));
    }

    /**
     * Helper method to create standardized error responses
     */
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