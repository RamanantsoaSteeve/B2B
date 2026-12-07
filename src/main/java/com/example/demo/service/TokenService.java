package com.example.demo.service;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String BEARER_PREFIX = "Bearer ";

    private final byte[] secretBytes;
    private final long expirationSeconds;

    public TokenService(
            @Value("${app.token.secret}") String secret,
            @Value("${app.token.expiration-seconds:900}") long expirationSeconds) {
        this.secretBytes = secret.trim().getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = expirationSeconds;
    }

    public IssuedToken issueToken(UUID userId, String email, String role) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(expirationSeconds);

        String rawPayload = userId + "|" + email + "|" + role + "|" + expiresAt.getEpochSecond();
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(rawPayload.getBytes(StandardCharsets.UTF_8));
        String signature = sign(encodedPayload);

        return new IssuedToken(encodedPayload + "." + signature, expiresAt);
    }

    public TokenPayload verifyAndParse(String token) {
        if (token == null || !token.contains(".")) {
            throw new IllegalArgumentException("Token invalide");
        }

        String[] parts = token.split("\\.", 2);
        String encodedPayload = parts[0];
        String providedSignature = parts[1];

        String expectedSignature = sign(encodedPayload);
        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                providedSignature.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Signature du token invalide");
        }

        String decoded = new String(
                Base64.getUrlDecoder().decode(encodedPayload),
                StandardCharsets.UTF_8);
        String[] fields = decoded.split("\\|", 4);
        if (fields.length != 4) {
            throw new IllegalArgumentException("Contenu du token invalide");
        }

        Instant expiresAt = Instant.ofEpochSecond(Long.parseLong(fields[3]));
        if (Instant.now().isAfter(expiresAt)) {
            throw new IllegalArgumentException("Token expiré");
        }

        return new TokenPayload(
                UUID.fromString(fields[0]),
                fields[1],
                fields[2],
                expiresAt);
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Impossible de signer le token", e);
        }
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }

    public record TokenPayload(UUID userId, String email, String role, Instant expiresAt) {
    }

    public String extractBearerToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            throw new IllegalArgumentException("Header Authorization Bearer manquant ou invalide");
        }
        return authorizationHeader.substring(BEARER_PREFIX.length()).trim();
    }

}