package com.cloud.computing.exception;

public class UsernameChangeNotAllowedException extends RuntimeException {
    public UsernameChangeNotAllowedException(String message) {
        super(message);
    }
}
