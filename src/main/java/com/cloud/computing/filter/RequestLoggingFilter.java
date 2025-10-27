package com.cloud.computing.filter;

import com.cloud.computing.service.MetricsService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(1)  // Execute before other filters
public class RequestLoggingFilter implements Filter {

    private static final Logger logger = LoggerFactory.getLogger(RequestLoggingFilter.class);
    private final MetricsService metricsService;

    public RequestLoggingFilter(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        long startTime = System.currentTimeMillis();
        String method = httpRequest.getMethod();
        String uri = httpRequest.getRequestURI();
        String queryString = httpRequest.getQueryString();
        String fullUrl = queryString != null ? uri + "?" + queryString : uri;
        String remoteAddr = httpRequest.getRemoteAddr();

        // Log incoming request
        logger.info("Incoming request: {} {} from IP: {}", method, fullUrl, remoteAddr);

        try {
            // Process the request
            chain.doFilter(request, response);
        } finally {
            // Log response details
            int statusCode = httpResponse.getStatus();
            long duration = System.currentTimeMillis() - startTime;

            // Log based on status code with appropriate level
            if (statusCode >= 500) {
                logger.error("Request completed: {} {} - Status: {} (Server Error) - Duration: {}ms - IP: {}",
                        method, uri, statusCode, duration, remoteAddr);
            } else if (statusCode >= 400) {
                logger.warn("Request completed: {} {} - Status: {} (Client Error) - Duration: {}ms - IP: {}",
                        method, uri, statusCode, duration, remoteAddr);
            } else if (statusCode >= 300) {
                logger.info("Request completed: {} {} - Status: {} (Redirect) - Duration: {}ms - IP: {}",
                        method, uri, statusCode, duration, remoteAddr);
            } else {
                logger.info("Request completed: {} {} - Status: {} (Success) - Duration: {}ms - IP: {}",
                        method, uri, statusCode, duration, remoteAddr);
            }

            // Track metrics for all requests (including errors)
            metricsService.incrementApiCounter(uri, method);
            metricsService.recordApiTime(uri, method, startTime);
        }
    }
}