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
    SecurityFilterChain filterChain(HttpSecurity http, CustomBasicAuthProvider provider) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(provider)
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()
                        // Public endpoints
                        .requestMatchers(HttpMethod.GET, "/healthz/**").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/healthz/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/healthz/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/healthz").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/healthz").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/healthz").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/healthz").permitAll()


                        .requestMatchers(HttpMethod.GET, "/v1/product/**").permitAll()

                        // User create (public) and allow POST to /v1/user/{id} so controller can 405 it
                        .requestMatchers(HttpMethod.POST, "/v1/user").permitAll()
                        .requestMatchers(HttpMethod.POST, "/v1/user/*").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/v1/user/*").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/v1/user/*").permitAll()

                        // Allow POST to /v1/product/{id} so controller can 405 it (create is still auth)
                        .requestMatchers(HttpMethod.POST, "/v1/product/*").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/v1/product/*").permitAll()

                        // Let HEAD/OPTIONS reach controllers to return 405 (no body) with Allow header
                        .requestMatchers(HttpMethod.HEAD, "/v1/product/**", "/v1/user/**", "/healthz/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/v1/product/**", "/v1/user/**", "/healthz/**").permitAll()
                        .anyRequest().authenticated()
                )
                .httpBasic(h -> h.authenticationEntryPoint((req, res, ex) -> {
                    res.addHeader("WWW-Authenticate", "Basic realm=\"api\"");
                    res.setStatus(401);
                }))
                .build();
    }

}
