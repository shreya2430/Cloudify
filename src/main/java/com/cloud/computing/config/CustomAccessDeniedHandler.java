package com.cloud.computing.config;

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

        // Check if this is an unsupported HTTP method
        if ("HEAD".equals(method) || "OPTIONS".equals(method) ||
                "PUT".equals(method) || "PATCH".equals(method)) {
            logger.error("Blocked unsupported method {} on {}", method, uri);
            response.setStatus(HttpStatus.METHOD_NOT_ALLOWED.value());
            response.getWriter().flush();
            return;
        }

        // Regular access denied (authenticated but no permission) - return 403
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.getWriter().flush();
    }
}