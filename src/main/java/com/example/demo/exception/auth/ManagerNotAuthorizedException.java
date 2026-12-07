package com.example.demo.exception.auth;

public class ManagerNotAuthorizedException extends RuntimeException {
    public ManagerNotAuthorizedException(String message) {
        super(message);
    }
}