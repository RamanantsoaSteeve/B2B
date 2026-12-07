package com.example.demo.exception.product;

import java.util.UUID;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(UUID productId, String productName, int requested, int available) {
        super(String.format(
                "Stock insuffisant pour '%s' (%s) : demandé = %d, disponible = %d",
                productName, productId, requested, available));
    }
}