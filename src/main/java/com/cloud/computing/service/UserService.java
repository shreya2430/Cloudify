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

@Service
public class UserService {

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MetricsService metricsService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, MetricsService metricsService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.metricsService = metricsService;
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

        dbStartTime = System.currentTimeMillis();
        User savedUser = userRepository.save(user);
        metricsService.recordDbQueryTime("saveUser", dbStartTime);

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

    private UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getAccountCreated().toString(),
                user.getAccountUpdated().toString()
        );
    }
}