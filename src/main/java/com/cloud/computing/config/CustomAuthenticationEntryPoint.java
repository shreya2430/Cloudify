package com.cloud.computing.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger logger = LoggerFactory.getLogger(CustomAuthenticationEntryPoint.class);

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {

        String method = request.getMethod();
        String uri = request.getRequestURI();

        logger.error("Authentication error at {} [{}]: {}", uri, method, authException.getMessage());

        // Block unsupported methods with 405 (no body)
        if ("HEAD".equals(method) || "OPTIONS".equals(method) ||
                "PUT".equals(method) || "PATCH".equals(method)) {
            logger.error("Blocked unsupported method {} on {}", method, uri);
            response.setStatus(HttpStatus.METHOD_NOT_ALLOWED.value());
            response.getWriter().flush();
            return;
        }

        // Check if it's a service error (database down, etc)
        if (authException instanceof AuthenticationServiceException) {
            logger.error("Service unavailable error: {}", authException.getMessage());
            response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
            response.getWriter().flush();
            return;
        }

        // Regular authentication failure - return 401 (no body)
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader("WWW-Authenticate", "Basic realm=\"api\"");
        response.getWriter().flush();
    }
}