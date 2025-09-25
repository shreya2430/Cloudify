package com.cloud.computing.controller;

import com.cloud.computing.exception.DatabaseException;
import com.cloud.computing.service.HealthzService;
import jakarta.servlet.http.HttpServletRequest;
import org.hibernate.exception.JDBCConnectionException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.*;

@RestController
public class HealthzController {

    private final HealthzService healthzService;

    public HealthzController(HealthzService healthzService) {
        this.healthzService = healthzService;
    }

    @GetMapping("/healthz")
    public ResponseEntity<Void> healthz(@RequestBody(required = false) String body,
                                        HttpServletRequest request) {
        // 1) Reject Authorization header
        String authz = request.getHeader("Authorization");
        if (authz != null && !authz.isBlank()) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
        }

        // 2) Reject query parameters
        if (!request.getParameterMap().isEmpty()) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
        }

        // 3) Reject request body
        if (body != null && !body.isEmpty()) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
        }

        // 4) DB connectivity check
        try {
            healthzService.recordHealthz();
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.OK);
        } catch (DatabaseException | JDBCConnectionException |
                 DataAccessException | CannotCreateTransactionException e) {
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.SERVICE_UNAVAILABLE);
        }
    }


    @RequestMapping(value = "/healthz", method = {
            RequestMethod.HEAD, RequestMethod.OPTIONS,
            RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE
    })
    public ResponseEntity<Void> healthzWrongMethod() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowOnlyGet())
                .build();
    }

    @RequestMapping(value = "/healthz/**", method = {
            RequestMethod.GET, RequestMethod.HEAD, RequestMethod.OPTIONS,
            RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE
    })
    public ResponseEntity<Void> healthzExtraPath() {
        return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
    }

    private static HttpHeaders noCacheHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate");
        h.add(HttpHeaders.PRAGMA, "no-cache");
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }

    private static HttpHeaders allowOnlyGet() {
        HttpHeaders h = new HttpHeaders();
        h.add(HttpHeaders.ALLOW, "GET");
        h.add("X-Content-Type-Options", "nosniff");
        return h;
    }
}