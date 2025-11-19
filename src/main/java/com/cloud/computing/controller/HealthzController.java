package com.cloud.computing.controller;

import com.cloud.computing.service.HealthzService;
import com.cloud.computing.service.MetricsService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class HealthzController {

    private static final Logger logger = LoggerFactory.getLogger(HealthzController.class);
    private final HealthzService healthzService;
    private final MetricsService metricsService;

    public HealthzController(HealthzService healthzService, MetricsService metricsService) {
        this.healthzService = healthzService;
        this.metricsService = metricsService;
    }

    @GetMapping("/healthz")
    public ResponseEntity<Void> healthz(@RequestBody(required = false) String body,
                                        HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String endpoint = "/healthz";
        String method = "GET";

        logger.info("GET request received at {}", endpoint);
        metricsService.incrementApiCounter(endpoint, method);

        try {
            // 1) Reject Authorization header
            String authz = request.getHeader("Authorization");
            if (authz != null && !authz.isBlank()) {
                logger.warn("Authorization header provided on healthz endpoint");
                return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
            }

            // 2) Reject query parameters
            if (!request.getParameterMap().isEmpty()) {
                logger.warn("Query parameters provided on healthz endpoint");
                return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
            }

            // 3) Reject request body
            if (body != null && !body.isEmpty()) {
                logger.warn("Request body provided on healthz endpoint");
                return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.BAD_REQUEST);
            }

            // 4) DB connectivity check
            healthzService.recordHealthz();
            logger.info("demo test Healthz check passed - database connection successful");
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Healthz check failed - database connection error: ", e);
            return new ResponseEntity<>(null, noCacheHeaders(), HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            metricsService.recordApiTime(endpoint, method, startTime);
            logger.debug("GET {} completed in {}ms", endpoint, System.currentTimeMillis() - startTime);
        }
    }

    @RequestMapping(value = "/healthz", method = {
            RequestMethod.HEAD, RequestMethod.OPTIONS,
            RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE
    })
    public ResponseEntity<Void> healthzWrongMethod() {
        logger.warn("Invalid HTTP method used on /healthz endpoint");
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(allowOnlyGet())
                .build();
    }

    @RequestMapping(value = "/healthz/**", method = {
            RequestMethod.GET, RequestMethod.HEAD, RequestMethod.OPTIONS,
            RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE
    })
    public ResponseEntity<Void> healthzExtraPath() {
        logger.warn("Extra path provided after /healthz");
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