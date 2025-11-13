package com.cloud.computing.config;

import com.cloud.computing.exception.AccountNotVerifiedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger logger = LoggerFactory.getLogger(CustomAccessDeniedHandler.class);

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {

        String method = request.getMethod();
        String uri = request.getRequestURI();

        logger.error("Access denied at {} [{}]: {}", uri, method, accessDeniedException.getMessage());

        // Handle email not verified case
        if (accessDeniedException instanceof AccountNotVerifiedException) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType("application/json");
            response.getWriter().write(String.format(
                    "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"%s\",\"timestamp\":\"%s\",\"path\":\"%s\"}",
                    accessDeniedException.getMessage(),
                    java.time.Instant.now(),
                    uri
            ));
            response.getWriter().flush();
            return;
        }

        // Check if this is an unsupported HTTP method
        if ("HEAD".equals(method) || "OPTIONS".equals(method) ||
                "PUT".equals(method) || "PATCH".equals(method)) {
            logger.error("Blocked unsupported method {} on {}", method, uri);

            // Add Allow header based on endpoint
            String allowHeader = getAllowedMethods(uri);
            if (allowHeader != null) {
                response.setHeader("Allow", allowHeader);
            }

            response.setStatus(HttpStatus.METHOD_NOT_ALLOWED.value());
            response.getWriter().flush();
            return;
        }

        // Regular access denied (authenticated but no permission) - return 403
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.getWriter().flush();
    }

    private String getAllowedMethods(String uri) {
        if (uri.equals("/healthz")) {
            return "GET";
        } else if (uri.matches("/v1/user/\\d+")) {
            return "GET, PUT";
        } else if (uri.equals("/v1/user")) {
            return "POST";
        } else if (uri.matches("/v1/product/\\d+")) {
            return "GET, PUT, PATCH, DELETE";
        } else if (uri.equals("/v1/product")) {
            return "POST";
        } else if (uri.matches("/v1/product/\\d+/image")) {
            return "GET, POST";
        } else if (uri.matches("/v1/product/\\d+/image/\\d+")) {
            return "GET, DELETE";
        }
        return null;
    }
}