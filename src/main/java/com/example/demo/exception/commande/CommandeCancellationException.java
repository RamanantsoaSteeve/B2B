package com.example.demo.exception.commande;

public class CommandeCancellationException extends RuntimeException {
    public CommandeCancellationException(String message) {
        super(message);
    }
}