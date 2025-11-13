package com.cloud.computing.exception;

import org.springframework.security.access.AccessDeniedException;

public class AccountNotVerifiedException extends AccessDeniedException {
    public AccountNotVerifiedException(String message) {
        super(message);
    }
}