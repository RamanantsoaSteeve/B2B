package com.example.demo.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ProductDto {

        private ProductDto() {
        }

        public sealed interface ProductWriteRequest permits CreateProductRequest, UpdateProductRequest {

                String name();

                String description();

                BigDecimal price();

                Integer stockQuantity();
        }

        public record CreateProductRequest(
                        @NotBlank(message = "Le nom du produit est obligatoire") @Size(max = 150) String name,
                        @Size(max = 1000) String description,
                        @NotNull(message = "Le prix est obligatoire") @DecimalMin(value = "0.0", inclusive = false, message = "Le prix doit être supérieur à 0") BigDecimal price,
                        @NotNull(message = "La quantité en stock est obligatoire") @Min(value = 0, message = "La quantité ne peut pas être négative") Integer stockQuantity,
                        Boolean active) implements ProductWriteRequest {
        }

        public record UpdateProductRequest(
                        @NotBlank(message = "Le nom du produit est obligatoire") @Size(max = 150, message = "Le nom ne doit pas dépasser 150 caractères") String name,
                        @Size(max = 500, message = "La description ne doit pas dépasser 500 caractères") String description,
                        @NotNull(message = "Le prix est obligatoire") @DecimalMin(value = "0.01", message = "Le prix doit être supérieur à 0") @Digits(integer = 10, fraction = 2, message = "Format de prix invalide") BigDecimal price,
                        @NotNull(message = "La quantité en stock est obligatoire") @Min(value = 0, message = "La quantité en stock ne peut pas être négative") Integer stockQuantity,
                        @NotNull(message = "Le statut actif est obligatoire") Boolean active)
                        implements ProductWriteRequest {
        }

        public record DeactivateProductRequest(String reason) {
        }

        public record ProductSearchCriteria(
                        String keyword,
                        BigDecimal minPrice,
                        BigDecimal maxPrice,
                        Boolean active,
                        UUID managerId,
                        @Min(0) Integer page,
                        @Min(1) Integer size,
                        String sortBy,
                        String direction) {
                public int safePage() {
                        return page != null && page >= 0 ? page : 0;
                }

                public int safeSize(int defaultSize, int maxSize) {
                        if (size == null || size <= 0) {
                                return defaultSize;
                        }
                        return Math.min(size, maxSize);
                }
        }

        public record ProductResponse(
                        UUID id,
                        UUID managerId,
                        String managerEmail,
                        String name,
                        String description,
                        BigDecimal price,
                        Integer stockQuantity,
                        Boolean active,
                        Instant createdAt) {
        }

        public record ProductSummaryResponse(
                        UUID id,
                        String name,
                        String description,
                        BigDecimal price,
                        Integer stockQuantity,
                        Boolean active,
                        Instant createdAt) {
        }

        public record PagedProductResponse(
                        List<ProductSummaryResponse> items,
                        int page,
                        int size,
                        long totalElements,
                        int totalPages,
                        boolean hasNext) {
        }
}