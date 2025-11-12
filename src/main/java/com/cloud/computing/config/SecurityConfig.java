package com.cloud.computing.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,
                                    CustomBasicAuthProvider provider,
                                    CustomAuthenticationEntryPoint authEntryPoint,
                                    CustomAccessDeniedHandler accessDeniedHandler) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(provider)
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()

                        // ========== HEALTHZ ENDPOINT ==========
                        .requestMatchers(HttpMethod.GET, "/healthz").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/healthz").denyAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/healthz").denyAll()
                        .requestMatchers(HttpMethod.POST, "/healthz").denyAll()
                        .requestMatchers(HttpMethod.PUT, "/healthz").denyAll()
                        .requestMatchers(HttpMethod.PATCH, "/healthz").denyAll()
                        .requestMatchers(HttpMethod.DELETE, "/healthz").denyAll()
                        // Allow extra paths to reach controller for 400 response
                        .requestMatchers("/healthz/**").permitAll()
                        .requestMatchers("/v1/product/*/**").permitAll()

                        // ========== USER ENDPOINTS ==========

                        .requestMatchers(HttpMethod.POST, "/v1/user").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/user/verify").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/user/*").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/v1/user/*").authenticated()
                        .requestMatchers(HttpMethod.HEAD, "/v1/user/**").denyAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/v1/user/**").denyAll()
                        .requestMatchers(HttpMethod.PATCH, "/v1/user/*").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/v1/user/*").permitAll()

                        // ========== PRODUCT ENDPOINTS ==========
                        .requestMatchers(HttpMethod.GET, "/v1/product/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/v1/product").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/v1/product/*").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/v1/product/*").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/v1/product/*").authenticated()
                        .requestMatchers(HttpMethod.HEAD, "/v1/product/**").denyAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/v1/product/**").denyAll()

                        // ========== IMAGE ENDPOINTS ==========
                        // Block unsupported methods FIRST (before authentication check)
                        .requestMatchers(HttpMethod.HEAD, "/v1/product/*/image/**").denyAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/v1/product/*/image/**").denyAll()
                        .requestMatchers(HttpMethod.PUT, "/v1/product/*/image/**").denyAll()
                        .requestMatchers(HttpMethod.PATCH, "/v1/product/*/image/**").denyAll()

                        // Public: GET images
                        .requestMatchers(HttpMethod.GET, "/v1/product/*/image/**").permitAll()

                        // Authenticated: POST/DELETE images
                        .requestMatchers(HttpMethod.POST, "/v1/product/*/image").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/v1/product/*/image/*").authenticated()

                        // Default: require authentication
                        .anyRequest().authenticated()
                )
                .httpBasic(h -> h.authenticationEntryPoint(authEntryPoint))
                .exceptionHandling(ex -> ex.accessDeniedHandler(accessDeniedHandler))
                .build();
    }
}