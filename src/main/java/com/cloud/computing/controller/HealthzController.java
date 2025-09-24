package com.cloud.computing.controller;

import com.cloud.computing.exception.DatabaseException;
import com.cloud.computing.service.HealthzService;
import org.hibernate.exception.JDBCConnectionException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

@RestController
public class HealthzController {

    private final HealthzService healthzService;

    public HealthzController(HealthzService healthzService) {
        this.healthzService = healthzService;
    }

    @GetMapping("/healthz")
    public ResponseEntity<Void> healthz(@RequestBody(required = false) String body,
                                        HttpServletRequest request) {

        // 1) Reject any Authorization header
        String authz = request.getHeader("Authorization");
        if (authz != null && !authz.isBlank()) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
        }

        // 2) Reject any query parameters
        if (!request.getParameterMap().isEmpty()) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
        }

        // 3) Reject any request body
        if (body != null && !body.isEmpty()) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
        }

        // 4) Check DB connectivity
        try {
            healthzService.recordHealthz();
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.OK);
        } catch (DatabaseException | JDBCConnectionException |
                 DataAccessException | CannotCreateTransactionException e) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    // Catch-all for extra path segments like /healthz/next → 400
    @GetMapping("/healthz/**")
    public ResponseEntity<Void> healthzExtraPath(HttpServletRequest request) {
        return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
    }

    /** Utility to add strict no-cache headers */
    private static HttpHeaders noCacheHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate");
        h.add(HttpHeaders.PRAGMA, "no-cache");
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }
}