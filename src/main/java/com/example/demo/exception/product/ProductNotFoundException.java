package com.example.demo.exception.product;

import java.util.UUID;

public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(UUID productId) {
        super("Produit introuvable avec l'identifiant : " + productId);
    }
}