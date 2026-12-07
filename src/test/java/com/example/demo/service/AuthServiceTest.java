package com.example.demo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.demo.dto.AuthDto.ClientAuthResponse;
import com.example.demo.dto.AuthDto.ClientResponse;
import com.example.demo.dto.AuthDto.ManagerAuthResponse;
import com.example.demo.dto.AuthDto.ManagerResponse;
import com.example.demo.dto.AuthDto.RegisterClientRequest;
import com.example.demo.dto.AuthDto.RegisterManagerRequest;
import com.example.demo.dto.AuthDto.TokenInfo;
import com.example.demo.entity.Client;
import com.example.demo.entity.Manager;
import com.example.demo.entity.ManagerStatus;
import com.example.demo.exception.auth.EmailAlreadyExistsException;
import com.example.demo.mapper.AuthMapper;
import com.example.demo.repository.AppUserRepository;
import com.example.demo.repository.ClientRepository;
import com.example.demo.repository.ManagerRepository;
import com.example.demo.service.TokenService.IssuedToken;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService — Tests unitaires")
class AuthServiceTest {

        @Mock
        private AppUserRepository appUserRepository;
        @Mock
        private ManagerRepository managerRepository;
        @Mock
        private ClientRepository clientRepository;
        @Mock
        private PasswordEncoder passwordEncoder;
        @Mock
        private ValidatorService validatorService;
        @Mock
        private AuthMapper authMapper;
        @Mock
        private TokenService tokenService;

        @InjectMocks
        private AuthService authService;

        private Instant now;
        private Instant expiresAt;

        @BeforeEach
        void setUp() {
                now = Instant.parse("2026-12-04T10:00:00Z");
                expiresAt = Instant.parse("2026-12-05T10:00:00Z");
        }

        @Nested
        @DisplayName("registerManager")
        class RegisterManagerTests {

                @Test
                @DisplayName("doit normaliser les champs, encoder le mot de passe, créer un manager PENDING et retourner le token")
                void shouldRegisterManagerSuccessfully() {
                        // Given
                        var request = new RegisterManagerRequest(
                                        "  Alice Dupont  ",
                                        "  ALICE.DUPONT@Example.COM  ",
                                        "SecretPass!123",
                                        "  +261 34 00 000 00  ",
                                        "  Atelier Design  ",
                                        "  Soarano  ",
                                        "  Madagascar  ");
                        String expectedEmail = "alice.dupont@example.com";
                        String encodedPassword = "$2a$10$encodedManagerPassword";
                        UUID generatedId = UUID.randomUUID();

                        Manager persistedManager = new Manager(
                                        "Alice Dupont",
                                        expectedEmail,
                                        encodedPassword,
                                        "+261 34 00 000 00",
                                        "Atelier Design",
                                        "Soarano",
                                        "Madagascar",
                                        ManagerStatus.PENDING);
                        setField(persistedManager, "id", generatedId);

                        ManagerResponse mappedProfile = new ManagerResponse(
                                        generatedId,
                                        "Alice Dupont",
                                        expectedEmail,
                                        "+261 34 00 000 00",
                                        "Atelier Design",
                                        "Soarano",
                                        "Madagascar",
                                        ManagerStatus.PENDING,
                                        0,
                                        now);
                        IssuedToken issuedToken = new IssuedToken("jwt-manager-token", expiresAt);

                        given(appUserRepository.existsByEmailIgnoreCase(expectedEmail)).willReturn(false);
                        given(passwordEncoder.encode("SecretPass!123")).willReturn(encodedPassword);
                        given(managerRepository.save(any(Manager.class))).willReturn(persistedManager);
                        given(authMapper.toManagerResponse(persistedManager)).willReturn(mappedProfile);
                        given(tokenService.issueToken(generatedId, expectedEmail, "MANAGER")).willReturn(issuedToken);

                        // When
                        ManagerAuthResponse response = authService.registerManager(request);

                        // Then
                        ArgumentCaptor<Manager> managerCaptor = ArgumentCaptor.forClass(Manager.class);
                        then(managerRepository).should().save(managerCaptor.capture());

                        Manager captured = managerCaptor.getValue();
                        assertThat(captured.getFullName()).isEqualTo("Alice Dupont");
                        assertThat(captured.getEmail()).isEqualTo(expectedEmail);
                        assertThat(captured.getPasswordHash()).isEqualTo(encodedPassword);
                        assertThat(captured.getPersonalPhone()).isEqualTo("+261 34 00 000 00");
                        assertThat(captured.getServiceName()).isEqualTo("Atelier Design");
                        assertThat(captured.getLocation()).isEqualTo("Soarano");
                        assertThat(captured.getCountry()).isEqualTo("Madagascar");
                        assertThat(captured.getStatus()).isEqualTo(ManagerStatus.PENDING);

                        assertThat(response.manager()).isEqualTo(mappedProfile);
                        assertThat(response.token()).isEqualTo(
                                        new TokenInfo("jwt-manager-token", "Bearer", expiresAt));

                        InOrder order = inOrder(appUserRepository, validatorService, passwordEncoder, managerRepository,
                                        tokenService);
                        order.verify(appUserRepository).existsByEmailIgnoreCase(expectedEmail);
                        order.verify(validatorService).validate(expectedEmail, "SecretPass!123");
                        order.verify(passwordEncoder).encode("SecretPass!123");
                        order.verify(managerRepository).save(any(Manager.class));
                        order.verify(tokenService).issueToken(generatedId, expectedEmail, "MANAGER");
                }

                @Test
                @DisplayName("doit lever EmailAlreadyExistsException sans encoder ni sauvegarder si l'email existe déjà")
                void shouldThrowWhenEmailAlreadyExists() {
                        // Given
                        var request = new RegisterManagerRequest(
                                        "Alice Dupont",
                                        "Existing@Example.com",
                                        "SecretPass!123",
                                        "+261 34 00 000 00",
                                        "Atelier Design",
                                        "Soarano",
                                        "Madagascar");
                        given(appUserRepository.existsByEmailIgnoreCase("existing@example.com")).willReturn(true);

                        // When / Then
                        assertThatThrownBy(() -> authService.registerManager(request))
                                        .isInstanceOf(EmailAlreadyExistsException.class);

                        then(validatorService).shouldHaveNoInteractions();
                        then(passwordEncoder).shouldHaveNoInteractions();
                        then(managerRepository).should(never()).save(any());
                        verifyNoInteractions(clientRepository, authMapper, tokenService);
                }

                @Test
                @DisplayName("doit propager l'exception de ValidatorService sans sauvegarder le manager")
                void shouldPropagateValidationExceptionBeforeSaving() {
                        // Given
                        var request = new RegisterManagerRequest(
                                        "Alice Dupont",
                                        "alice@example.com",
                                        "123",
                                        "+261 34 00 000 00",
                                        "Atelier Design",
                                        "Soarano",
                                        "Madagascar");
                        RuntimeException validationError = new IllegalArgumentException("Mot de passe trop faible");

                        given(appUserRepository.existsByEmailIgnoreCase("alice@example.com")).willReturn(false);
                        willThrow(validationError).given(validatorService).validate("alice@example.com", "123");

                        // When / Then
                        assertThatThrownBy(() -> authService.registerManager(request))
                                        .isSameAs(validationError);

                        then(passwordEncoder).shouldHaveNoInteractions();
                        then(managerRepository).should(never()).save(any());
                        verifyNoInteractions(tokenService, authMapper);
                }
        }

        @Nested
        @DisplayName("registerClient")
        class RegisterClientTests {

                @Test
                @DisplayName("doit créer un client avec email normalisé, passwordHash encodé, mapping actif et rôle CLIENT")
                void shouldRegisterClientSuccessfully() {
                        // Given
                        var request = new RegisterClientRequest(
                                        "  Bob Martin  ",
                                        "  Bob.Martin@Example.COM  ",
                                        "ClientPass!456");
                        String expectedEmail = "bob.martin@example.com";
                        String encodedPassword = "$2a$10$encodedClientPassword";
                        UUID clientId = UUID.randomUUID();

                        Client persistedClient = new Client(
                                        "Bob Martin",
                                        expectedEmail,
                                        encodedPassword);
                        setField(persistedClient, "id", clientId);

                        ClientResponse mappedClient = new ClientResponse(
                                        clientId,
                                        "Bob Martin",
                                        expectedEmail,
                                        "LOCAL",
                                        true,
                                        0,
                                        now);
                        IssuedToken issuedToken = new IssuedToken("jwt-client-token", expiresAt);

                        given(appUserRepository.existsByEmailIgnoreCase(expectedEmail)).willReturn(false);
                        given(passwordEncoder.encode("ClientPass!456")).willReturn(encodedPassword);
                        given(clientRepository.save(any(Client.class))).willReturn(persistedClient);
                        given(authMapper.toClientResponse(persistedClient, true)).willReturn(mappedClient);
                        given(tokenService.issueToken(clientId, expectedEmail, "CLIENT")).willReturn(issuedToken);

                        // When
                        ClientAuthResponse response = authService.registerClient(request);

                        // Then
                        ArgumentCaptor<Client> clientCaptor = ArgumentCaptor.forClass(Client.class);
                        then(clientRepository).should().save(clientCaptor.capture());

                        Client captured = clientCaptor.getValue();
                        assertThat(captured.getFullName()).isEqualTo("Bob Martin");
                        assertThat(captured.getEmail()).isEqualTo(expectedEmail);
                        assertThat(captured.getPasswordHash()).isEqualTo(encodedPassword);

                        then(authMapper).should().toClientResponse(persistedClient, true);
                        assertThat(response.client()).isEqualTo(mappedClient);
                        assertThat(response.token()).isEqualTo(
                                        new TokenInfo("jwt-client-token", "Bearer", expiresAt));
                }

                @Test
                @DisplayName("doit lever EmailAlreadyExistsException si l'email du client existe déjà")
                void shouldThrowWhenClientEmailAlreadyExists() {
                        // Given
                        var request = new RegisterClientRequest(
                                        "Bob Martin",
                                        "bob@example.com",
                                        "ClientPass!456");
                        given(appUserRepository.existsByEmailIgnoreCase("bob@example.com")).willReturn(true);

                        // When / Then
                        assertThatThrownBy(() -> authService.registerClient(request))
                                        .isInstanceOf(EmailAlreadyExistsException.class);

                        then(validatorService).shouldHaveNoInteractions();
                        then(passwordEncoder).shouldHaveNoInteractions();
                        then(clientRepository).should(never()).save(any());
                        verifyNoInteractions(managerRepository, authMapper, tokenService);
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