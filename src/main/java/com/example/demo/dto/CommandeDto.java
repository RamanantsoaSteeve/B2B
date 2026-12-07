package com.example.demo.dto;

import com.example.demo.entity.CommandeStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
public final class CommandeDto {

        public record CreateCommandeRequest(
                        @NotEmpty(message = "La commande doit contenir au moins un produit") @Valid List<CommandeItemRequest> items) {
        }

        public record CommandeItemRequest(
                        @NotNull(message = "L'identifiant du produit est obligatoire") UUID productId,
                        @NotNull(message = "La quantité est obligatoire") @Min(value = 1, message = "La quantité minimale est 1") Integer quantity) {
        }

        public record CommandeResponse(
                        UUID id,
                        UUID clientId,
                        CommandeStatus status,
                        BigDecimal totalAmount,
                        List<CommandeItemResponse> items,
                        Instant createdAt) {
        }

        public record CommandeItemResponse(
                        UUID productId,
                        String productName,
                        Integer quantity,
                        BigDecimal unitPrice,
                        BigDecimal subTotal) {
        }

        public record UpdateCommandeStatusRequest(
                        @NotNull(message = "Le nouveau statut est obligatoire") CommandeStatus status) {
        }

}