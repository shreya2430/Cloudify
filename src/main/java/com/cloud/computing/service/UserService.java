package com.cloud.computing.service;

import com.cloud.computing.dto.UserCreateRequest;
import com.cloud.computing.dto.UserResponse;
import com.cloud.computing.dto.UserUpdateRequest;
import com.cloud.computing.entity.User;
import com.cloud.computing.exception.UserAlreadyExistsException;
import com.cloud.computing.exception.UserNotFoundException;
import com.cloud.computing.exception.UsernameChangeNotAllowedException;
import com.cloud.computing.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class UserService {

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MetricsService metricsService;
    private final SnsService snsService;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       MetricsService metricsService,
                       SnsService snsService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.metricsService = metricsService;
        this.snsService = snsService;
    }

    public UserResponse createUser(UserCreateRequest request) {
        long dbStartTime = System.currentTimeMillis();
        if (userRepository.existsByUsernameIgnoreCase(request.username())) {
            metricsService.recordDbQueryTime("checkUserExists", dbStartTime);
            throw new UserAlreadyExistsException("User with email " + request.username() + " already exists");
        }
        metricsService.recordDbQueryTime("checkUserExists", dbStartTime);

        Instant now = Instant.now();
        User user = new User();

        user.setUsername(request.username().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setAccountCreated(now);
        user.setAccountUpdated(now);

        // ========== ADD EMAIL VERIFICATION FIELDS ==========
        String verificationToken = UUID.randomUUID().toString();
        Instant tokenExpiry = now.plusSeconds(60);  // 1 minute from now

        user.setVerificationToken(verificationToken);
        user.setTokenExpiry(tokenExpiry);
        user.setEmailVerified(false);
        // ==================================================

        dbStartTime = System.currentTimeMillis();
        User savedUser = userRepository.save(user);
        metricsService.recordDbQueryTime("saveUser", dbStartTime);

        // ========== PUBLISH TO SNS ==========
        snsService.publishUserVerificationMessage(
                savedUser.getUsername(),
                verificationToken,
                savedUser.getFirstName()
        );
        // ====================================

        logger.info("User created: username={}, userId={}", savedUser.getUsername(), savedUser.getId());
        return toUserResponse(savedUser);
    }

    public UserResponse getUserById(long userId) {
        long dbStartTime = System.currentTimeMillis();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        metricsService.recordDbQueryTime("findUserById", dbStartTime);

        return toUserResponse(user);
    }

    public void updateUser(UserUpdateRequest request, Long userId) {
        long dbStartTime = System.currentTimeMillis();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        metricsService.recordDbQueryTime("findUserById", dbStartTime);

        if (request.username() != null && !request.username().equalsIgnoreCase(user.getUsername())) {
            throw new UsernameChangeNotAllowedException("Username (email) cannot be changed");
        }

        boolean hasChanges = false;

        if (request.firstName() != null && !request.firstName().equals(user.getFirstName())) {
            user.setFirstName(request.firstName());
            hasChanges = true;
        }

        if (request.lastName() != null && !request.lastName().equals(user.getLastName())) {
            user.setLastName(request.lastName());
            hasChanges = true;
        }

        if (request.password() != null && !request.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.password()));
            hasChanges = true;
        }

        if (hasChanges) {
            user.setAccountUpdated(Instant.now());
            dbStartTime = System.currentTimeMillis();
            userRepository.save(user);
            metricsService.recordDbQueryTime("updateUser", dbStartTime);
            logger.info("User updated: userId={}", userId);
        }
    }

    public UserResponse getUserByUsername(String username) {
        long dbStartTime = System.currentTimeMillis();
        User user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        metricsService.recordDbQueryTime("findUserByUsername", dbStartTime);

        return toUserResponse(user);
    }

    // ========== METHOD FOR EMAIL VERIFICATION ==========
    public void verifyEmail(String email, String token) {
        long dbStartTime = System.currentTimeMillis();
        User user = userRepository.findByUsernameIgnoreCase(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        metricsService.recordDbQueryTime("findUserByUsername", dbStartTime);

        // Check if already verified
        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            logger.info("Email already verified for user: {}", email);
            return;  // Already verified, nothing to do
        }

        // Check if token matches
        if (token == null || !token.equals(user.getVerificationToken())) {
            throw new IllegalArgumentException("Invalid verification token");
        }

        // Check if token expired
        if (user.getTokenExpiry() == null || Instant.now().isAfter(user.getTokenExpiry())) {
            logger.warn("Verification token expired for user: {}, expiry was: {}", email, user.getTokenExpiry());
            throw new IllegalArgumentException("Verification token has expired");
        }

        // Mark as verified
        user.setEmailVerified(true);
        user.setVerificationToken(null);
        user.setTokenExpiry(null);
        user.setAccountUpdated(Instant.now());

        dbStartTime = System.currentTimeMillis();
        userRepository.save(user);
        metricsService.recordDbQueryTime("verifyEmail", dbStartTime);

        logger.info("Email verified successfully for user: {}", email);
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getAccountCreated().toString(),
                user.getAccountUpdated().toString(),
                user.getEmailVerified()
        );
    }
}