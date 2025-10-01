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
import org.springframework.http.HttpHeaders;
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

    private static HttpHeaders allowForUserId() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.ALLOW, "GET, PUT");           // what /v1/user/{id} supports
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }

    private static HttpHeaders allowForUserRoot() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.ALLOW, "POST");               // what /v1/user supports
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

        // Reject Authorization header on public endpoint
        String authz = request.getHeader("Authorization");
        if (authz != null && !authz.isBlank()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Authorization header is not allowed for this public endpoint",
                    request.getRequestURI());
        }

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
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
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

        if (!request.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

        if (hasRequestBody(request)) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Request body is not allowed for GET requests", request.getRequestURI());
        }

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
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    @PutMapping(value = "/{userId}", consumes = "application/json")
    public ResponseEntity<?> update(@PathVariable long userId,
                                    @Valid @RequestBody UserUpdateRequest req,
                                    Authentication auth,
                                    HttpServletRequest request) {

        if (userId <= 0) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Invalid user ID", request.getRequestURI());
        }

        if (!request.getParameterMap().isEmpty()) {
            return createErrorResponse(HttpStatus.BAD_REQUEST,
                    "Query parameters are not allowed for this endpoint", request.getRequestURI());
        }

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
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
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