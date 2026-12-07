package com.example.demo.exception.product;

import java.util.UUID;

public class ProductUnavailableException extends RuntimeException {
    public ProductUnavailableException(UUID productId, String productName) {
        super("Le produit '" + productName + "' (" + productId + ") est actuellement inactif.");
    }
}