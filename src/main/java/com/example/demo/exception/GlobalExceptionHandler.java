package com.example.demo.exception;

import com.example.demo.dto.AuthDto.ApiErrorResponse;
import com.example.demo.dto.AuthDto.ApiErrorResponse.FieldValidationError;
import com.example.demo.exception.auth.EmailAlreadyExistsException;
import com.example.demo.exception.auth.InvalidCredentialsException;
import com.example.demo.exception.auth.InvalidGoogleTokenException;
import com.example.demo.exception.auth.ManagerNotAuthorizedException;
import com.example.demo.exception.auth.WeakPasswordException;
import com.example.demo.exception.product.InsufficientStockException;
import com.example.demo.exception.product.ProductNotFoundException;
import com.example.demo.exception.product.ProductUnavailableException;

import jakarta.validation.ConstraintViolationException;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
        private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.BAD_REQUEST.value(),
                                "INVALID_REQUEST_FORMAT",
                                "Le corps de la requête est absent, mal formé ou ne respecte pas le format attendu.",
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
        }

        @ExceptionHandler(ConstraintViolationException.class)
        public ResponseEntity<ApiErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
                List<FieldValidationError> fieldErrors = ex.getConstraintViolations()
                                .stream()
                                .map(v -> new FieldValidationError(v.getPropertyPath().toString(), v.getMessage()))
                                .toList();

                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.BAD_REQUEST.value(),
                                "CONSTRAINT_VIOLATION",
                                "Un ou plusieurs paramètres ne respectent pas le format attendu.",
                                Instant.now(),
                                fieldErrors);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
        }

        @ExceptionHandler(ForbiddenException.class)
        public ResponseEntity<ApiErrorResponse> handleForbidden(ForbiddenException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.FORBIDDEN.value(),
                                "FORBIDDEN",
                                ex.getMessage(),
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
        }

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.FORBIDDEN.value(),
                                "ACCESS_DENIED",
                                "Accès refusé : vous n'avez pas les droits nécessaires pour cette action.",
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
        }

        @ExceptionHandler(Exception.class)
        public ResponseEntity<ApiErrorResponse> handleServerError(Exception ex) {
                log.error("Erreur interne inattendue", ex);

                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                                "INTERNAL_SERVER_ERROR",
                                "Une erreur interne est survenue. Veuillez réessayer plus tard.",
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
                List<FieldValidationError> errors = ex.getBindingResult().getFieldErrors().stream()
                                .map(err -> new FieldValidationError(err.getField(), err.getDefaultMessage()))
                                .toList();

                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiErrorResponse(
                                HttpStatus.BAD_REQUEST.value(),
                                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                                "Erreur de validation des données",
                                Instant.now(),
                                errors));
        }

        @ExceptionHandler(EmailAlreadyExistsException.class)
        public ResponseEntity<ApiErrorResponse> handleEmailExists(EmailAlreadyExistsException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiErrorResponse(
                                HttpStatus.CONFLICT.value(),
                                HttpStatus.CONFLICT.getReasonPhrase(),
                                ex.getMessage(),
                                Instant.now(),
                                List.of()));
        }

        @ExceptionHandler(InvalidGoogleTokenException.class)
        public ResponseEntity<ApiErrorResponse> handleEInvalidGoogleException(InvalidGoogleTokenException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiErrorResponse(
                                HttpStatus.CONFLICT.value(),
                                HttpStatus.CONFLICT.getReasonPhrase(),
                                ex.getMessage(),
                                Instant.now(),
                                List.of()));
        }

        @ExceptionHandler(WeakPasswordException.class)
        public ResponseEntity<ApiErrorResponse> handleWeakPassword(WeakPasswordException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiErrorResponse(
                                HttpStatus.BAD_REQUEST.value(),
                                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                                ex.getMessage(),
                                Instant.now(),
                                List.of()));
        }

        @ExceptionHandler(DataIntegrityViolationException.class)
        public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiErrorResponse(
                                HttpStatus.CONFLICT.value(),
                                HttpStatus.CONFLICT.getReasonPhrase(),
                                "Conflit d'intégrité des données",
                                Instant.now(),
                                List.of()));
        }

        @ExceptionHandler(InvalidCredentialsException.class)
        public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.UNAUTHORIZED.value(),
                                "INVALID_CREDENTIALS",
                                ex.getMessage(),
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(body);
        }

        @ExceptionHandler(ManagerNotAuthorizedException.class)
        public ResponseEntity<ApiErrorResponse> handleManagerNotAuthorized(ManagerNotAuthorizedException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.FORBIDDEN.value(),
                                "MANAGER_NOT_AUTHORIZED",
                                ex.getMessage(),
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
        }

        @ExceptionHandler(ProductNotFoundException.class)
        public ResponseEntity<ApiErrorResponse> handleProductNotFound(ProductNotFoundException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.NOT_FOUND.value(),
                                "PRODUCT_NOT_FOUND",
                                ex.getMessage(),
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
        }

        @ExceptionHandler(ProductUnavailableException.class)
        public ResponseEntity<ApiErrorResponse> handleProductUnavailableException(ProductUnavailableException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.CONFLICT.value(),
                                HttpStatus.CONFLICT.getReasonPhrase(),
                                ex.getMessage(),
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
        }

        @ExceptionHandler(InsufficientStockException.class)
        public ResponseEntity<ApiErrorResponse> handleInsufficientStock(InsufficientStockException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.BAD_REQUEST.value(),
                                HttpStatus.NOT_FOUND.getReasonPhrase(),
                                ex.getMessage(),
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
        }

        @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
        public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
                ApiErrorResponse body = new ApiErrorResponse(
                                HttpStatus.METHOD_NOT_ALLOWED.value(),
                                "METHOD_NOT_ALLOWED",
                                "Méthode HTTP non supportée : " + ex.getMethod(),
                                Instant.now(),
                                List.of());
                return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(body);
        }
}