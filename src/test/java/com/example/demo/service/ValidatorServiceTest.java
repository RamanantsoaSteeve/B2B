package com.example.demo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.example.demo.dto.AuthDto.ClientResponse;
import com.example.demo.dto.AuthDto.CurrentUser;
import com.example.demo.dto.AuthDto.ManagerResponse;
import com.example.demo.entity.Client;
import com.example.demo.entity.Commande;
import com.example.demo.entity.CommandeStatus;
import com.example.demo.entity.Manager;
import com.example.demo.entity.ManagerStatus;
import com.example.demo.exception.auth.WeakPasswordException;
import com.example.demo.repository.ClientRepository;
import com.example.demo.repository.ManagerRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.service.TokenService.TokenPayload;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("ValidatorService — Tests unitaires")
class ValidatorServiceTest {

    @Mock
    private ManagerRepository managerRepository;
    @Mock
    private TokenService tokenService;
    @Mock
    private ClientRepository clientRepository;
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ValidatorService validatorService;

    private static final String TOKEN = "valid.user.token";
    private Instant expiresAt;
    private Instant createdAt;

    @BeforeEach
    void setUp() {
        expiresAt = Instant.parse("2026-12-05T10:00:00Z");
        createdAt = Instant.parse("2026-12-04T09:00:00Z");
    }

    @Nested
    @DisplayName("validate")
    class ValidateTests {

        @Test
        @DisplayName("doit accepter un mot de passe fort ne contenant pas la partie locale de l'email")
        void shouldAcceptStrongPasswordWithoutEmailLocalPart() {
            assertThatCode(() -> validatorService.validate("alice@example.com", "StrongPass!2026"))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("doit rejeter un mot de passe trop court ou sans caractère spécial/majuscule/chiffre")
        void shouldRejectWeakPasswordPattern() {
            assertThatThrownBy(() -> validatorService.validate("alice@example.com", null))
                    .isInstanceOf(WeakPasswordException.class);

            assertThatThrownBy(() -> validatorService.validate("alice@example.com", "Sh!1A"))
                    .isInstanceOf(WeakPasswordException.class);

            assertThatThrownBy(() -> validatorService.validate("alice@example.com", "NoSpecial1234"))
                    .isInstanceOf(WeakPasswordException.class);
        }

        @Test
        @DisplayName("doit rejeter un mot de passe contenant la partie locale de l'email (insensible à la casse)")
        void shouldRejectPasswordContainingEmailLocalPart() {
            assertThatThrownBy(() -> validatorService.validate("Alice.Dupont@example.com", "MyAlice.Dupont!1"))
                    .isInstanceOf(WeakPasswordException.class)
                    .hasMessage("Le mot de passe ne doit pas contenir la partie locale de l'email");
        }
    }

    @Nested
    @DisplayName("getCurrentUser")
    class GetCurrentUserTests {

        @Test
        @DisplayName("doit retourner un ManagerResponse avec catalogSize à jour pour un token MANAGER")
        void shouldReturnManagerResponseForManagerToken() {
            // Given
            UUID managerId = UUID.randomUUID();
            Manager manager = new Manager(
                    "Alice Manager",
                    "alice@example.com",
                    "hashed",
                    "+261340000000",
                    "Atelier Web",
                    "Soarano",
                    "Madagascar",
                    ManagerStatus.ACTIVE);
            setField(manager, "id", managerId);
            setField(manager, "createdAt", createdAt);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "alice@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(manager));
            given(productRepository.countByManagerId(managerId)).willReturn(7L);

            // When
            CurrentUser currentUser = validatorService.getCurrentUser(TOKEN);

            // Then
            assertThat(currentUser).isInstanceOf(ManagerResponse.class);
            ManagerResponse response = (ManagerResponse) currentUser;
            assertThat(response.id()).isEqualTo(managerId);
            assertThat(response.email()).isEqualTo("alice@example.com");
            assertThat(response.status()).isEqualTo(ManagerStatus.ACTIVE);
            assertThat(response.catalogSize()).isEqualTo(7);
            assertThat(response.createdAt()).isEqualTo(createdAt);
        }

        @Test
        @DisplayName("doit retourner un ClientResponse avec le nombre de commandes pour un token CLIENT")
        void shouldReturnClientResponseForClientToken() {
            // Given
            UUID clientId = UUID.randomUUID();
            Client client = new Client("Bob Client", "bob@example.com", "hashed");
            setField(client, "id", clientId);
            setField(client, "createdAt", createdAt);
            client.getCommandes().add(new Commande(client, CommandeStatus.CONFIRMED, new BigDecimal("50.00")));
            client.getCommandes().add(new Commande(client, CommandeStatus.PENDING, new BigDecimal("20.00")));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(clientId, "bob@example.com", "CLIENT", expiresAt));
            given(clientRepository.findById(clientId)).willReturn(Optional.of(client));

            // When
            CurrentUser currentUser = validatorService.getCurrentUser(TOKEN);

            // Then
            assertThat(currentUser).isInstanceOf(ClientResponse.class);
            ClientResponse response = (ClientResponse) currentUser;
            assertThat(response.id()).isEqualTo(clientId);
            assertThat(response.email()).isEqualTo("bob@example.com");
            assertThat(response.authProvider()).isEqualTo("LOCAL");
            assertThat(response.newClient()).isFalse();
            assertThat(response.commandesCount()).isEqualTo(2);
            assertThat(response.createdAt()).isEqualTo(createdAt);
        }

        @Test
        @DisplayName("doit rejeter un rôle utilisateur inconnu")
        void shouldRejectUnknownRole() {
            // Given
            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(UUID.randomUUID(), "user@example.com", "ADMIN", expiresAt));

            // When / Then
            assertThatThrownBy(() -> validatorService.getCurrentUser(TOKEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Rôle utilisateur inconnu");

            then(managerRepository).shouldHaveNoInteractions();
            then(clientRepository).shouldHaveNoInteractions();
        }
    }

    @Nested
    @DisplayName("updateManagerStatus")
    class UpdateManagerStatusTests {

        @Test
        @DisplayName("doit mettre à jour le statut du manager et persister le changement")
        void shouldUpdateAndSaveManagerStatus() {
            // Given
            UUID managerId = UUID.randomUUID();
            Manager manager = new Manager(
                    "Alice Manager",
                    "alice@example.com",
                    "hashed",
                    "+261340000000",
                    "Atelier Web",
                    "Soarano",
                    "Madagascar",
                    ManagerStatus.PENDING);
            setField(manager, "id", managerId);
            setField(manager, "createdAt", createdAt);

            given(managerRepository.findById(managerId)).willReturn(Optional.of(manager));
            given(managerRepository.save(manager)).willReturn(manager);
            given(productRepository.countByManagerId(managerId)).willReturn(3L);

            // When
            ManagerResponse updated = validatorService.updateManagerStatus(managerId, ManagerStatus.ACTIVE);

            // Then
            assertThat(manager.getStatus()).isEqualTo(ManagerStatus.ACTIVE);
            assertThat(updated.status()).isEqualTo(ManagerStatus.ACTIVE);
            assertThat(updated.catalogSize()).isEqualTo(3);
            then(managerRepository).should().save(manager);
        }

        @Test
        @DisplayName("doit lever IllegalArgumentException si le manager n'existe pas")
        void shouldThrowWhenManagerNotFound() {
            // Given
            UUID missingId = UUID.randomUUID();
            given(managerRepository.findById(missingId)).willReturn(Optional.empty());

            // When / Then
            assertThatThrownBy(() -> validatorService.updateManagerStatus(missingId, ManagerStatus.SUSPENDED))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Manager introuvable");

            then(managerRepository).should(never()).save(any());
        }
    }

    private static void setField(Object target, String fieldName, Object value) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new AssertionError("Impossible de définir le champ " + fieldName, e);
            }
        }
        throw new AssertionError("Champ introuvable : " + fieldName);
    }
}