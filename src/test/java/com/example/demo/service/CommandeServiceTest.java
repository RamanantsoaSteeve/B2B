package com.example.demo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.example.demo.dto.CommandeDto.CommandeItemRequest;
import com.example.demo.dto.CommandeDto.CommandeResponse;
import com.example.demo.dto.CommandeDto.CreateCommandeRequest;
import com.example.demo.entity.Client;
import com.example.demo.entity.Commande;
import com.example.demo.entity.CommandeItem;
import com.example.demo.entity.CommandeStatus;
import com.example.demo.entity.Product;
import com.example.demo.exception.auth.ManagerNotAuthorizedException;
import com.example.demo.exception.commande.CommandeCancellationException;
import com.example.demo.exception.product.InsufficientStockException;
import com.example.demo.exception.product.ProductUnavailableException;
import com.example.demo.repository.ClientRepository;
import com.example.demo.repository.CommandeRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.service.TokenService.TokenPayload;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
@DisplayName("CommandeService — Tests unitaires")
class CommandeServiceTest {

    @Mock
    private ClientRepository clientRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private CommandeRepository commandeRepository;
    @Mock
    private TokenService tokenService;

    @InjectMocks
    private CommandeService commandeService;

    private static final String TOKEN = "valid.test.token";
    private UUID clientId;
    private Client client;
    private Instant expiresAt;

    @BeforeEach
    void setUp() {
        clientId = UUID.randomUUID();
        expiresAt = Instant.parse("2026-12-05T10:00:00Z");

        client = new Client("Client Test", "client@example.com", "hashed");
        setField(client, "id", clientId);
    }

    @Nested
    @DisplayName("createCommande")
    class CreateCommandeTests {

        @Test
        @DisplayName("doit agréger les quantités d'un même produit, décrémenter le stock et calculer le total")
        void shouldCreateCommandeAndAggregateDuplicateProducts() {
            // Given
            UUID productId = UUID.randomUUID();
            Product product = new Product();
            product.setId(productId);
            product.setName("Clavier mécanique");
            product.setPrice(new BigDecimal("49.999"));
            product.setStockQuantity(10);
            product.setActive(true);

            var request = new CreateCommandeRequest(List.of(
                    new CommandeItemRequest(productId, 2),
                    new CommandeItemRequest(productId, 3)));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(clientId, "client@example.com", "CLIENT", expiresAt));
            given(clientRepository.findById(clientId)).willReturn(Optional.of(client));
            given(productRepository.findByIdForUpdate(productId)).willReturn(Optional.of(product));
            given(commandeRepository.save(any(Commande.class))).willAnswer(invocation -> {
                Commande c = invocation.getArgument(0);
                setField(c, "id", UUID.randomUUID());
                setField(c, "createdAt", Instant.parse("2026-12-04T10:00:00Z"));
                return c;
            });

            // When
            CommandeResponse response = commandeService.createCommande(TOKEN, request);

            // Then
            assertThat(product.getStockQuantity()).isEqualTo(5);
            assertThat(response.clientId()).isEqualTo(clientId);
            assertThat(response.status()).isEqualTo(CommandeStatus.CONFIRMED);
            assertThat(response.totalAmount()).isEqualByComparingTo("250.00");
            assertThat(response.items()).hasSize(1);
            assertThat(response.items().get(0).quantity()).isEqualTo(5);
            assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("50.00");
            assertThat(response.items().get(0).subTotal()).isEqualByComparingTo("250.00");

            then(productRepository).should().findByIdForUpdate(productId);
            then(commandeRepository).should().save(any(Commande.class));
        }

        @Test
        @DisplayName("doit refuser la création si le rôle du token n'est pas CLIENT")
        void shouldRejectNonClientRole() {
            // Given
            var request = new CreateCommandeRequest(List.of(
                    new CommandeItemRequest(UUID.randomUUID(), 1)));
            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(UUID.randomUUID(), "mgr@example.com", "MANAGER", expiresAt));

            // When / Then
            assertThatThrownBy(() -> commandeService.createCommande(TOKEN, request))
                    .isInstanceOf(ManagerNotAuthorizedException.class);

            then(clientRepository).shouldHaveNoInteractions();
            then(productRepository).shouldHaveNoInteractions();
            then(commandeRepository).should(never()).save(any());
        }

        @Test
        @DisplayName("doit lever ProductUnavailableException si le produit est inactif")
        void shouldThrowWhenProductInactive() {
            // Given
            UUID productId = UUID.randomUUID();
            Product inactiveProduct = new Product();
            inactiveProduct.setId(productId);
            inactiveProduct.setName("Produit archivé");
            inactiveProduct.setPrice(new BigDecimal("20.00"));
            inactiveProduct.setStockQuantity(5);
            inactiveProduct.setActive(false);

            var request = new CreateCommandeRequest(List.of(
                    new CommandeItemRequest(productId, 1)));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(clientId, "client@example.com", "CLIENT", expiresAt));
            given(clientRepository.findById(clientId)).willReturn(Optional.of(client));
            given(productRepository.findByIdForUpdate(productId)).willReturn(Optional.of(inactiveProduct));

            // When / Then
            assertThatThrownBy(() -> commandeService.createCommande(TOKEN, request))
                    .isInstanceOf(ProductUnavailableException.class);

            assertThat(inactiveProduct.getStockQuantity()).isEqualTo(5);
            then(commandeRepository).should(never()).save(any());
        }

        @Test
        @DisplayName("doit lever InsufficientStockException si le stock est insuffisant")
        void shouldThrowWhenStockInsufficient() {
            // Given
            UUID productId = UUID.randomUUID();
            Product product = new Product();
            product.setId(productId);
            product.setName("Souris sans fil");
            product.setPrice(new BigDecimal("30.00"));
            product.setStockQuantity(2);
            product.setActive(true);

            var request = new CreateCommandeRequest(List.of(
                    new CommandeItemRequest(productId, 3)));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(clientId, "client@example.com", "CLIENT", expiresAt));
            given(clientRepository.findById(clientId)).willReturn(Optional.of(client));
            given(productRepository.findByIdForUpdate(productId)).willReturn(Optional.of(product));

            // When / Then
            assertThatThrownBy(() -> commandeService.createCommande(TOKEN, request))
                    .isInstanceOf(InsufficientStockException.class);

            assertThat(product.getStockQuantity()).isEqualTo(2);
            then(commandeRepository).should(never()).save(any());
        }
    }

    @Nested
    @DisplayName("transitionStatus et cancelCommande")
    class TransitionStatusTests {

        @Test
        @DisplayName("doit permettre à un MANAGER de passer une commande de PENDING à CONFIRMED")
        void shouldAllowManagerToConfirmPendingCommande() {
            // Given
            UUID commandeId = UUID.randomUUID();
            Commande commande = buildCommande(commandeId, client, CommandeStatus.PENDING, new BigDecimal("100.00"));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(UUID.randomUUID(), "mgr@example.com", "MANAGER", expiresAt));
            given(commandeRepository.findWithItemsById(commandeId)).willReturn(Optional.of(commande));
            given(commandeRepository.save(commande)).willReturn(commande);

            // When
            CommandeResponse response = commandeService.transitionStatus(
                    TOKEN, commandeId, CommandeStatus.CONFIRMED);

            // Then
            assertThat(commande.getStatus()).isEqualTo(CommandeStatus.CONFIRMED);
            assertThat(response.status()).isEqualTo(CommandeStatus.CONFIRMED);
        }

        @Test
        @DisplayName("doit restaurer le stock quand une commande CONFIRMED est annulée par son propriétaire CLIENT")
        void shouldRestockWhenClientCancelsConfirmedCommande() {
            // Given
            UUID commandeId = UUID.randomUUID();
            UUID productId = UUID.randomUUID();

            Product lockedProduct = new Product();
            lockedProduct.setId(productId);
            lockedProduct.setName("Casque audio");
            lockedProduct.setStockQuantity(4);
            lockedProduct.setActive(true);

            Commande commande = buildCommande(commandeId, client, CommandeStatus.CONFIRMED, new BigDecimal("80.00"));
            CommandeItem item = new CommandeItem(commande, lockedProduct, 2, new BigDecimal("40.00"));
            commande.getItems().add(item);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(clientId, "client@example.com", "CLIENT", expiresAt));
            given(commandeRepository.findWithItemsById(commandeId)).willReturn(Optional.of(commande));
            given(productRepository.findByIdForUpdate(productId)).willReturn(Optional.of(lockedProduct));
            given(commandeRepository.save(commande)).willReturn(commande);

            // When
            CommandeResponse response = commandeService.cancelCommande(TOKEN, commandeId);

            // Then
            assertThat(lockedProduct.getStockQuantity()).isEqualTo(6);
            assertThat(commande.getStatus()).isEqualTo(CommandeStatus.CANCELLED);
            assertThat(response.status()).isEqualTo(CommandeStatus.CANCELLED);
        }

        @Test
        @DisplayName("doit refuser qu'un CLIENT confirme une commande")
        void shouldRejectClientConfirmingCommande() {
            // Given
            UUID commandeId = UUID.randomUUID();
            Commande commande = buildCommande(commandeId, client, CommandeStatus.PENDING, new BigDecimal("50.00"));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(clientId, "client@example.com", "CLIENT", expiresAt));
            given(commandeRepository.findWithItemsById(commandeId)).willReturn(Optional.of(commande));

            // When / Then
            assertThatThrownBy(() -> commandeService.transitionStatus(
                    TOKEN, commandeId, CommandeStatus.CONFIRMED))
                    .isInstanceOf(ManagerNotAuthorizedException.class);

            then(commandeRepository).should(never()).save(any());
        }

        @Test
        @DisplayName("doit refuser toute transition depuis CANCELLED")
        void shouldRejectTransitionFromCancelled() {
            // Given
            UUID commandeId = UUID.randomUUID();
            Commande commande = buildCommande(commandeId, client, CommandeStatus.CANCELLED, new BigDecimal("50.00"));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(UUID.randomUUID(), "mgr@example.com", "MANAGER", expiresAt));
            given(commandeRepository.findWithItemsById(commandeId)).willReturn(Optional.of(commande));

            // When / Then
            assertThatThrownBy(() -> commandeService.transitionStatus(
                    TOKEN, commandeId, CommandeStatus.CONFIRMED))
                    .isInstanceOf(CommandeCancellationException.class);

            then(commandeRepository).should(never()).save(any());
        }
    }

    @Nested
    @DisplayName("getCommandeById")
    class GetCommandeByIdTests {

        @Test
        @DisplayName("doit refuser l'accès si la commande appartient à un autre client")
        void shouldRejectWhenCommandeBelongsToAnotherClient() {
            // Given
            UUID commandeId = UUID.randomUUID();
            Client otherClient = new Client("Autre Client", "other@example.com", "hashed");
            setField(otherClient, "id", UUID.randomUUID());

            Commande commande = buildCommande(commandeId, otherClient, CommandeStatus.CONFIRMED,
                    new BigDecimal("25.00"));

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(clientId, "client@example.com", "CLIENT", expiresAt));
            given(clientRepository.findById(clientId)).willReturn(Optional.of(client));
            given(commandeRepository.findWithItemsById(commandeId)).willReturn(Optional.of(commande));

            // When / Then
            assertThatThrownBy(() -> commandeService.getCommandeById(TOKEN, commandeId))
                    .isInstanceOf(ManagerNotAuthorizedException.class);
        }
    }

    private Commande buildCommande(UUID id, Client owner, CommandeStatus status, BigDecimal total) {
        Commande commande = new Commande(owner, status, total);
        setField(commande, "id", id);
        setField(commande, "createdAt", Instant.parse("2026-12-04T09:00:00Z"));
        return commande;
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