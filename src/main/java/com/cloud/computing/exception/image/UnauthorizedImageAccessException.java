package com.cloud.computing.exception.image;

public class UnauthorizedImageAccessException extends RuntimeException {
    public UnauthorizedImageAccessException(String message) {
        super(message);
    }
}