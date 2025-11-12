package com.cloud.computing.config;

import com.cloud.computing.entity.User;
import com.cloud.computing.exception.AccountNotVerifiedException;
import com.cloud.computing.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Collections;

@Component
public class CustomBasicAuthProvider implements AuthenticationProvider {
    private static final Logger logger = LoggerFactory.getLogger(CustomBasicAuthProvider.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomBasicAuthProvider(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String username = authentication.getName();
        String password = authentication.getCredentials().toString();

        try {
            User user = userRepository.findByUsernameIgnoreCase(username)
                    .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));

            if (!passwordEncoder.matches(password, user.getPassword())) {
                throw new BadCredentialsException("Invalid username or password");
            }

            // CHECK IF EMAIL IS VERIFIED
            if (!Boolean.TRUE.equals(user.getEmailVerified())) {
                logger.warn("Unverified user attempted to login: {}", username);
                throw new AccountNotVerifiedException("FORBIDDEN - You have not verified your email address.");
            }

            var principal = new UserPrincipal(user.getId(), user.getUsername());
            return new UsernamePasswordAuthenticationToken(principal, null, Collections.emptyList());

        } catch (BadCredentialsException | AccountNotVerifiedException e) {
            // Authentication failures through as 401
            throw e;
        } catch (Exception e) {
            // Everything else (database errors, unexpected errors) becomes 503
            logger.error("Service error during authentication: {}", e.getMessage(), e);
            throw new AuthenticationServiceException("Service temporarily unavailable", e);
        }
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}