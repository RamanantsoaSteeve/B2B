package com.example.demo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.service.TokenService.IssuedToken;
import com.example.demo.service.TokenService.TokenPayload;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("TokenService — Tests unitaires")
class TokenServiceTest {

    private static final String SECRET = "super-secret-test-key-minimum-32-chars!";
    private static final long EXPIRATION_SECONDS = 900L;

    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        tokenService = new TokenService(SECRET, EXPIRATION_SECONDS);
    }

    @Nested
    @DisplayName("issueToken et verifyAndParse")
    class IssueAndVerifyTests {

        @Test
        @DisplayName("doit émettre un token valide et restituer userId, email, role et expiresAt")
        void shouldIssueAndParseValidToken() {
            // Given
            UUID userId = UUID.randomUUID();
            String email = "alice@example.com";
            String role = "MANAGER";
            Instant beforeIssue = Instant.now();

            // When
            IssuedToken issued = tokenService.issueToken(userId, email, role);
            TokenPayload payload = tokenService.verifyAndParse(issued.token());

            // Then
            assertThat(issued.token()).contains(".");
            assertThat(issued.expiresAt())
                    .isAfterOrEqualTo(beforeIssue.plusSeconds(EXPIRATION_SECONDS))
                    .isBeforeOrEqualTo(Instant.now().plusSeconds(EXPIRATION_SECONDS));

            assertThat(payload.userId()).isEqualTo(userId);
            assertThat(payload.email()).isEqualTo(email);
            assertThat(payload.role()).isEqualTo(role);
            assertThat(payload.expiresAt()).isEqualTo(issued.expiresAt().truncatedTo(ChronoUnit.SECONDS));
        }

        @Test
        @DisplayName("doit trimer le secret injecté afin qu'il reste cohérent")
        void shouldTrimSecretOnConstruction() {
            // Given
            TokenService serviceWithSpaces = new TokenService("  " + SECRET + "  ", EXPIRATION_SECONDS);
            UUID userId = UUID.randomUUID();
            IssuedToken issued = serviceWithSpaces.issueToken(userId, "bob@example.com", "CLIENT");

            // When
            TokenPayload parsedWithTrimmedSecret = tokenService.verifyAndParse(issued.token());

            // Then
            assertThat(parsedWithTrimmedSecret.userId()).isEqualTo(userId);
            assertThat(parsedWithTrimmedSecret.email()).isEqualTo("bob@example.com");
            assertThat(parsedWithTrimmedSecret.role()).isEqualTo("CLIENT");
        }
    }

    @Nested
    @DisplayName("Cas d'erreur de verifyAndParse")
    class InvalidTokenTests {

        @Test
        @DisplayName("doit rejeter un token null ou sans point séparateur")
        void shouldRejectMalformedTokenFormat() {
            assertThatThrownBy(() -> tokenService.verifyAndParse(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Token invalide");

            assertThatThrownBy(() -> tokenService.verifyAndParse("tokenSansPoint"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Token invalide");
        }

        @Test
        @DisplayName("doit rejeter un token dont la signature a été modifiée")
        void shouldRejectTamperedSignature() {
            // Given
            IssuedToken issued = tokenService.issueToken(UUID.randomUUID(), "alice@example.com", "MANAGER");
            String[] parts = issued.token().split("\\.", 2);
            String tamperedToken = parts[0] + ".signatureFalsifiee";

            // When / Then
            assertThatThrownBy(() -> tokenService.verifyAndParse(tamperedToken))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Signature du token invalide");
        }

        @Test
        @DisplayName("doit rejeter un token signé avec un secret différent")
        void shouldRejectTokenSignedWithAnotherSecret() {
            // Given
            TokenService otherService = new TokenService("autre-cle-secrete-differente-123456", EXPIRATION_SECONDS);
            IssuedToken issuedByOther = otherService.issueToken(UUID.randomUUID(), "alice@example.com", "CLIENT");

            // When / Then
            assertThatThrownBy(() -> tokenService.verifyAndParse(issuedByOther.token()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Signature du token invalide");
        }

        @Test
        @DisplayName("doit rejeter un token dont le payload décodé ne contient pas 4 champs")
        void shouldRejectInvalidPayloadFieldCount() {
            // Given : on forge un token avec 3 champs au lieu de 4 et on le signe avec le
            // même secret
            String badRawPayload = UUID.randomUUID() + "|alice@example.com|MANAGER";
            String encodedBadPayload = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(badRawPayload.getBytes(StandardCharsets.UTF_8));
            String forgedToken = signWithTestSecret(encodedBadPayload);

            // When / Then
            assertThatThrownBy(() -> tokenService.verifyAndParse(forgedToken))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Contenu du token invalide");
        }

        @Test
        @DisplayName("doit rejeter un token expiré")
        void shouldRejectExpiredToken() {
            // Given : expiration négative (-10s) pour garantir qu'il est déjà expiré
            TokenService expiredService = new TokenService(SECRET, -10L);
            IssuedToken expiredToken = expiredService.issueToken(UUID.randomUUID(), "alice@example.com", "CLIENT");

            // When / Then
            assertThatThrownBy(() -> expiredService.verifyAndParse(expiredToken.token()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Token expiré");
        }
    }

    @Nested
    @DisplayName("extractBearerToken")
    class ExtractBearerTokenTests {

        @Test
        @DisplayName("doit extraire et nettoyer le token après le préfixe Bearer ")
        void shouldExtractAndTrimBearerToken() {
            String extracted = tokenService.extractBearerToken("Bearer   abc.def.ghi   ");
            assertThat(extracted).isEqualTo("abc.def.ghi");
        }

        @Test
        @DisplayName("doit rejeter un header null, vide ou sans préfixe Bearer ")
        void shouldRejectInvalidAuthorizationHeader() {
            assertThatThrownBy(() -> tokenService.extractBearerToken(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Header Authorization Bearer manquant ou invalide");

            assertThatThrownBy(() -> tokenService.extractBearerToken("Basic dXNlcjpwYXNz"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Header Authorization Bearer manquant ou invalide");

            assertThatThrownBy(() -> tokenService.extractBearerToken("BearerTokenSansEspace"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Header Authorization Bearer manquant ou invalide");
        }
    }

    private String signWithTestSecret(String encodedPayload) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(
                    SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(encodedPayload.getBytes(StandardCharsets.UTF_8));
            String sig = Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
            return encodedPayload + "." + sig;
        } catch (Exception e) {
            throw new AssertionError("Impossible de signer le token de test", e);
        }
    }
}