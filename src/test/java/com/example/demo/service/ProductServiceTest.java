package com.example.demo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.example.demo.dto.ProductDto.CreateProductRequest;
import com.example.demo.dto.ProductDto.DeactivateProductRequest;
import com.example.demo.dto.ProductDto.PagedProductResponse;
import com.example.demo.dto.ProductDto.ProductResponse;
import com.example.demo.dto.ProductDto.ProductSearchCriteria;
import com.example.demo.dto.ProductDto.UpdateProductRequest;
import com.example.demo.entity.Manager;
import com.example.demo.entity.ManagerStatus;
import com.example.demo.entity.Product;
import com.example.demo.exception.auth.ManagerNotAuthorizedException;
import com.example.demo.exception.product.ProductNotFoundException;
import com.example.demo.repository.ManagerRepository;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProductService — Tests unitaires")
class ProductServiceTest {

    @Mock
    private ManagerRepository managerRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private TokenService tokenService;

    @InjectMocks
    private ProductService productService;

    private static final String TOKEN = "valid.manager.token";
    private UUID managerId;
    private Manager activeManager;
    private Instant expiresAt;
    private Instant createdAt;

    @BeforeEach
    void setUp() {
        managerId = UUID.randomUUID();
        expiresAt = Instant.parse("2026-12-05T10:00:00Z");
        createdAt = Instant.parse("2026-12-04T09:00:00Z");

        activeManager = new Manager(
                "Alice Manager",
                "alice@example.com",
                "hashedPassword",
                "+261340000000",
                "Boutique Tech",
                "Soarano",
                "Madagascar",
                ManagerStatus.ACTIVE);
        setField(activeManager, "id", managerId);
    }

    @Nested
    @DisplayName("createProduct")
    class CreateProductTests {

        @Test
        @DisplayName("doit créer un produit actif par défaut quand active est null et nettoyer les espaces")
        void shouldCreateProductWithDefaultActiveTrue() {
            // Given
            UUID productId = UUID.randomUUID();
            var request = new CreateProductRequest(
                    "  Écran 27 pouces  ",
                    "  IPS 144Hz  ",
                    new BigDecimal("299.99"),
                    15,
                    null);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "alice@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(activeManager));
            given(productRepository.save(any(Product.class))).willAnswer(invocation -> {
                Product p = invocation.getArgument(0);
                p.setId(productId);
                p.setCreatedAt(createdAt);
                return p;
            });

            // When
            ProductResponse response = productService.createProduct(TOKEN, request);

            // Then
            ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
            then(productRepository).should().save(captor.capture());

            Product savedEntity = captor.getValue();
            assertThat(savedEntity.getManager()).isEqualTo(activeManager);
            assertThat(savedEntity.getName()).isEqualTo("Écran 27 pouces");
            assertThat(savedEntity.getDescription()).isEqualTo("IPS 144Hz");
            assertThat(savedEntity.getPrice()).isEqualByComparingTo("299.99");
            assertThat(savedEntity.getStockQuantity()).isEqualTo(15);
            assertThat(savedEntity.getActive()).isTrue();

            assertThat(response.id()).isEqualTo(productId);
            assertThat(response.managerId()).isEqualTo(managerId);
            assertThat(response.managerEmail()).isEqualTo("alice@example.com");
            assertThat(response.active()).isTrue();
            assertThat(response.createdAt()).isEqualTo(createdAt);
        }

        @Test
        @DisplayName("doit refuser la création si le manager n'est pas ACTIVE")
        void shouldRejectWhenManagerNotActive() {
            // Given
            Manager pendingManager = new Manager(
                    "Pending Mgr",
                    "pending@example.com",
                    "hashed",
                    "+261341111111",
                    "Service",
                    "Soarano",
                    "Madagascar",
                    ManagerStatus.PENDING);
            setField(pendingManager, "id", managerId);

            var request = new CreateProductRequest(
                    "Produit",
                    "Desc",
                    new BigDecimal("10.00"),
                    5,
                    true);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "pending@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(pendingManager));

            // When / Then
            assertThatThrownBy(() -> productService.createProduct(TOKEN, request))
                    .isInstanceOf(ManagerNotAuthorizedException.class);

            then(productRepository).should(never()).save(any());
        }
    }

    @Nested
    @DisplayName("updateProduct et deactivateProduct")
    class UpdateAndDeactivateTests {

        @Test
        @DisplayName("doit mettre à jour un produit appartenant au manager")
        void shouldUpdateOwnedProduct() {
            // Given
            UUID productId = UUID.randomUUID();
            Product existing = buildProduct(productId, activeManager, "Ancien nom", "Ancienne desc",
                    new BigDecimal("50.00"), 3, true);

            var request = new UpdateProductRequest(
                    "  Nouveau nom  ",
                    null,
                    new BigDecimal("75.00"),
                    8,
                    false);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "alice@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(activeManager));
            given(productRepository.findById(productId)).willReturn(Optional.of(existing));
            given(productRepository.save(existing)).willReturn(existing);

            // When
            ProductResponse response = productService.updateProduct(TOKEN, productId, request);

            // Then
            assertThat(existing.getName()).isEqualTo("Nouveau nom");
            assertThat(existing.getDescription()).isNull();
            assertThat(existing.getPrice()).isEqualByComparingTo("75.00");
            assertThat(existing.getStockQuantity()).isEqualTo(8);
            assertThat(existing.getActive()).isFalse();
            assertThat(response.active()).isFalse();
        }

        @Test
        @DisplayName("doit refuser la mise à jour si le produit appartient à un autre manager")
        void shouldRejectWhenUpdatingProductOfAnotherManager() {
            // Given
            UUID productId = UUID.randomUUID();
            Manager otherManager = new Manager(
                    "Autre Mgr",
                    "autre@example.com",
                    "hashed",
                    "+261342222222",
                    "Autre Service",
                    "Analakely",
                    "Madagascar",
                    ManagerStatus.ACTIVE);
            setField(otherManager, "id", UUID.randomUUID());

            Product otherProduct = buildProduct(productId, otherManager, "Produit tiers", "Desc",
                    new BigDecimal("100.00"), 2, true);

            var request = new UpdateProductRequest("Hack", "Desc", new BigDecimal("1.00"), 1, true);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "alice@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(activeManager));
            given(productRepository.findById(productId)).willReturn(Optional.of(otherProduct));

            // When / Then
            assertThatThrownBy(() -> productService.updateProduct(TOKEN, productId, request))
                    .isInstanceOf(ManagerNotAuthorizedException.class);

            then(productRepository).should(never()).save(any());
        }

        @Test
        @DisplayName("doit désactiver un produit actif et appeler save")
        void shouldDeactivateActiveProduct() {
            // Given
            UUID productId = UUID.randomUUID();
            Product activeProduct = buildProduct(productId, activeManager, "Produit actif", "Desc",
                    new BigDecimal("40.00"), 4, true);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "alice@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(activeManager));
            given(productRepository.findById(productId)).willReturn(Optional.of(activeProduct));
            given(productRepository.save(activeProduct)).willReturn(activeProduct);

            // When
            ProductResponse response = productService.deactivateProduct(
                    TOKEN, productId, new DeactivateProductRequest("Rupture saisonnière"));

            // Then
            assertThat(activeProduct.getActive()).isFalse();
            assertThat(response.active()).isFalse();
            then(productRepository).should().save(activeProduct);
        }

        @Test
        @DisplayName("ne doit pas rappeler save si le produit est déjà inactif")
        void shouldNotSaveWhenProductAlreadyInactive() {
            // Given
            UUID productId = UUID.randomUUID();
            Product inactiveProduct = buildProduct(productId, activeManager, "Déjà inactif", "Desc",
                    new BigDecimal("40.00"), 0, false);

            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "alice@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(activeManager));
            given(productRepository.findById(productId)).willReturn(Optional.of(inactiveProduct));

            // When
            ProductResponse response = productService.deactivateProduct(TOKEN, productId, null);

            // Then
            assertThat(response.active()).isFalse();
            then(productRepository).should(never()).save(any());
        }

        @Test
        @DisplayName("doit lever ProductNotFoundException si le produit n'existe pas")
        void shouldThrowWhenProductNotFound() {
            // Given
            UUID missingId = UUID.randomUUID();
            given(tokenService.verifyAndParse(TOKEN))
                    .willReturn(new TokenPayload(managerId, "alice@example.com", "MANAGER", expiresAt));
            given(managerRepository.findById(managerId)).willReturn(Optional.of(activeManager));
            given(productRepository.findById(missingId)).willReturn(Optional.empty());

            // When / Then
            assertThatThrownBy(() -> productService.deactivateProduct(TOKEN, missingId, null))
                    .isInstanceOf(ProductNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("searchProducts")
    class SearchProductsTests {

        @Test
        @DisplayName("doit borner la taille à 50, sécuriser le champ de tri et paginer le résultat")
        @SuppressWarnings("unchecked")
        void shouldClampPageSizeAndFallbackInvalidSortField() {
            // Given
            var criteria = new ProductSearchCriteria(
                    "clavier",
                    new BigDecimal("200.00"),
                    new BigDecimal("50.00"),
                    true,
                    managerId,
                    1,
                    120,
                    "champInterdit",
                    "asc");

            Product p = buildProduct(UUID.randomUUID(), activeManager, "Clavier", "Méca",
                    new BigDecimal("80.00"), 10, true);
            Page<Product> mockedPage = new PageImpl<>(
                    List.of(p),
                    PageRequest.of(1, 50, Sort.by(Sort.Direction.ASC, "createdAt")),
                    51);

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            given(productRepository.findAll(any(Specification.class), pageableCaptor.capture()))
                    .willReturn(mockedPage);

            // When
            PagedProductResponse response = productService.searchProducts(criteria);

            // Then
            Pageable usedPageable = pageableCaptor.getValue();
            assertThat(usedPageable.getPageNumber()).isEqualTo(1);
            assertThat(usedPageable.getPageSize()).isEqualTo(50);
            assertThat(usedPageable.getSort().stream().findFirst())
                    .isPresent()
                    .get()
                    .satisfies(order -> {
                        assertThat(order.getProperty()).isEqualTo("createdAt");
                        assertThat(order.getDirection()).isEqualTo(Sort.Direction.ASC);
                    });

            assertThat(response.items()).hasSize(1);
            assertThat(response.items().get(0).name()).isEqualTo("Clavier");
            assertThat(response.totalElements()).isEqualTo(51);
            assertThat(response.hasNext()).isFalse();
            then(productRepository).should().findAll(any(Specification.class), eq(usedPageable));
        }
    }

    private Product buildProduct(
            UUID id,
            Manager owner,
            String name,
            String description,
            BigDecimal price,
            int stock,
            boolean active) {
        Product p = new Product();
        p.setId(id);
        p.setManager(owner);
        p.setName(name);
        p.setDescription(description);
        p.setPrice(price);
        p.setStockQuantity(stock);
        p.setActive(active);
        p.setCreatedAt(createdAt);
        return p;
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