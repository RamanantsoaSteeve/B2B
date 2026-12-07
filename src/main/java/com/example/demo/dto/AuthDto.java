package com.example.demo.dto;

import com.example.demo.entity.ManagerStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public sealed interface AuthDto {

        sealed interface CurrentUser extends AuthDto permits ManagerResponse, ClientResponse {
        }

        record RegisterManagerRequest(
                        @NotBlank(message = "Le nom complet est obligatoire") @Size(min = 2, max = 120) String fullName,
                        @NotBlank(message = "L'email est obligatoire") @Email(message = "Format d'email invalide") String email,
                        @NotBlank(message = "Le mot de passe est obligatoire") @Size(min = 8, max = 100) @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&._-]).+$", message = "Mot de passe : 8+ caractères, 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial") String password,
                        @NotBlank(message = "Le numéro personnel est obligatoire") @Pattern(regexp = "^\\+?[0-9\\s.-]{7,25}$", message = "Numéro personnel invalide") String personalPhone,
                        @NotBlank(message = "Le nom du service est obligatoire") @Size(max = 120) String serviceName,
                        @NotBlank(message = "Le lieu est obligatoire") @Size(max = 120) String location,
                        @NotBlank(message = "Le pays est obligatoire") @Size(max = 80) String country)
                        implements AuthDto {
        }

        record RegisterClientRequest(
                        @NotBlank(message = "Le nom complet est obligatoire") @Size(min = 2, max = 120) String fullName,
                        @NotBlank(message = "L'email est obligatoire") @Email(message = "Format d'email invalide") String email,
                        @NotBlank(message = "Le mot de passe est obligatoire") @Size(min = 8, max = 100) @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&._-]).+$", message = "Mot de passe : 8+ caractères, 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial") String password)
                        implements AuthDto {
        }

        record TokenInfo(
                        String accessToken,
                        String tokenType,
                        Instant expiresAt) implements AuthDto {
        }

        record ManagerAuthResponse(
                        ManagerResponse manager,
                        TokenInfo token) implements AuthDto {
        }

        record ClientAuthResponse(
                        ClientResponse client,
                        TokenInfo token) implements AuthDto {
        }

        record ManagerResponse(
                        UUID id,
                        String fullName,
                        String email,
                        String personalPhone,
                        String serviceName,
                        String location,
                        String country,
                        ManagerStatus status,
                        int catalogSize,
                        Instant createdAt) implements CurrentUser {
        }

        record ClientResponse(
                        UUID id,
                        String fullName,
                        String email,
                        String authProvider,
                        boolean newClient,
                        int commandesCount,
                        Instant createdAt) implements CurrentUser {
        }

        record GoogleClientAuthRequest(
                        @NotBlank(message = "Le token Google (idToken) est obligatoire") String idToken)
                        implements AuthDto {
        }

        record GoogleTokenInfoResponse(
                        String sub,
                        String email,
                        String email_verified,
                        String aud,
                        String name) implements AuthDto {
        }

        record ApiErrorResponse(
                        int status,
                        String error,
                        String message,
                        Instant timestamp,
                        List<FieldValidationError> validationErrors) implements AuthDto {
                public record FieldValidationError(String field, String message) {
                }
        }

        public record UpdateManagerStatusRequest(
                        @NotNull(message = "Le statut est obligatoire") ManagerStatus status) {
        }

}