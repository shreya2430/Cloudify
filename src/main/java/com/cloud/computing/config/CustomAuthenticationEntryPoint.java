package com.cloud.computing.config;

import com.cloud.computing.exception.AccountNotVerifiedException;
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

        // Handle email not verified - return 403
        if (authException instanceof AccountNotVerifiedException) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType("application/json");
            response.getWriter().write(String.format(
                    "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"%s\",\"timestamp\":\"%s\",\"path\":\"%s\"}",
                    authException.getMessage(),
                    java.time.Instant.now(),
                    uri
            ));
            response.getWriter().flush();
            return;
        }

        logger.error("Authentication error at {} [{}]: {}", uri, method, authException.getMessage());

        // Block unsupported methods with 405 (no body but with Allow header)
        if ("HEAD".equals(method) || "OPTIONS".equals(method) ||
                "PUT".equals(method) || "PATCH".equals(method) ||
                "POST".equals(method) || "DELETE".equals(method)) {

            // Check if this is genuinely an unsupported method for this endpoint
            if (isUnsupportedMethod(uri, method)) {
                logger.error("Blocked unsupported method {} on {}", method, uri);

                String allowHeader = getAllowedMethods(uri);
                if (allowHeader != null) {
                    response.setHeader("Allow", allowHeader);
                }

                response.setStatus(HttpStatus.METHOD_NOT_ALLOWED.value());
                response.getWriter().flush();
                return;
            }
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

    private boolean isUnsupportedMethod(String uri, String method) {
        // /healthz only supports GET
        if (uri.equals("/healthz")) {
            return !"GET".equals(method);
        }

        // /v1/user (root) only supports POST
        if (uri.equals("/v1/user")) {
            return !"POST".equals(method);  // OPTIONS is not POST, so unsupported
        }

        // /v1/user/{id} only supports GET, PUT
        if (uri.matches("/v1/user/\\d+")) {
            return !"GET".equals(method) && !"PUT".equals(method);
        }

        // /v1/product (root) only supports POST
        if (uri.equals("/v1/product")) {
            return !"POST".equals(method);  // OPTIONS is not POST, so unsupported
        }

        // /v1/product/{id} supports GET, PUT, PATCH, DELETE
        if (uri.matches("/v1/product/\\d+")) {
            return !"GET".equals(method) && !"PUT".equals(method) &&
                    !"PATCH".equals(method) && !"DELETE".equals(method);
        }

        // /v1/product/{id}/image supports GET, POST
        if (uri.matches("/v1/product/\\d+/image")) {
            return !"GET".equals(method) && !"POST".equals(method);
        }

        // /v1/product/{id}/image/{imageId} supports GET, DELETE
        if (uri.matches("/v1/product/\\d+/image/\\d+")) {
            return !"GET".equals(method) && !"DELETE".equals(method);
        }

        return false;
    }

    private String getAllowedMethods(String uri) {
        if (uri.equals("/healthz")) {
            return "GET";
        } else if (uri.equals("/v1/user")) {        // Root path
            return "POST";
        } else if (uri.matches("/v1/user/\\d+")) {  // With ID
            return "GET, PUT";
        } else if (uri.equals("/v1/product")) {      // Root path
            return "POST";
        } else if (uri.matches("/v1/product/\\d+")) { // With ID
            return "GET, PUT, PATCH, DELETE";
        } else if (uri.matches("/v1/product/\\d+/image")) {
            return "GET, POST";
        } else if (uri.matches("/v1/product/\\d+/image/\\d+")) {
            return "GET, DELETE";
        }
        return null;
    }
}