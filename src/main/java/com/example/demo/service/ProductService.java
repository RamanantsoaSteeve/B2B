package com.example.demo.service;

import com.example.demo.dto.ProductDto.CreateProductRequest;
import com.example.demo.dto.ProductDto.DeactivateProductRequest;
import com.example.demo.dto.ProductDto.PagedProductResponse;
import com.example.demo.dto.ProductDto.ProductResponse;
import com.example.demo.dto.ProductDto.ProductSearchCriteria;
import com.example.demo.dto.ProductDto.ProductSummaryResponse;
import com.example.demo.dto.ProductDto.ProductWriteRequest;
import com.example.demo.dto.ProductDto.UpdateProductRequest;
import com.example.demo.entity.Manager;
import com.example.demo.entity.ManagerStatus;
import com.example.demo.entity.Product;
import com.example.demo.exception.auth.ManagerNotAuthorizedException;
import com.example.demo.exception.product.ProductNotFoundException;
import com.example.demo.repository.ManagerRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.ProductSpecification;
import com.example.demo.service.TokenService.TokenPayload;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductService {

        private static final int DEFAULT_PAGE_SIZE = 20;
        private static final int MAX_PAGE_SIZE = 50;
        private static final String DEFAULT_SORT_FIELD = "createdAt";
        private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "price", "name", "stockQuantity");

        private final ManagerRepository managerRepository;
        private final ProductRepository productRepository;
        private final TokenService tokenService;

        @Transactional
        public ProductResponse createProduct(String token, CreateProductRequest request) {
                Manager manager = authenticateActiveManagerFromToken(token);
                boolean active = request.active() == null || request.active();

                Product product = new Product();
                product.setManager(manager);
                applyFields(product, request, active);

                Product saved = productRepository.save(product);
                return toProductResponse(saved, manager);
        }

        @Transactional
        public ProductResponse updateProduct(String token, UUID productId, UpdateProductRequest request) {
                Manager manager = authenticateActiveManagerFromToken(token);
                Product product = findOwnedProduct(productId, manager.getId());

                applyFields(product, request, request.active());

                Product updated = productRepository.save(product);
                return toProductResponse(updated, manager);
        }

        @Transactional
        public ProductResponse deactivateProduct(
                        String token,
                        UUID productId,
                        DeactivateProductRequest request) {
                Manager manager = authenticateActiveManagerFromToken(token);
                Product product = findOwnedProduct(productId, manager.getId());

                if (Boolean.TRUE.equals(product.getActive())) {
                        product.setActive(false);
                        product = productRepository.save(product);
                }

                return toProductResponse(product, manager);
        }

        @Transactional(readOnly = true)
        public PagedProductResponse searchProducts(ProductSearchCriteria criteria) {
                Pageable pageable = buildPageable(criteria);
                BigDecimal minPrice = criteria.minPrice();
                BigDecimal maxPrice = criteria.maxPrice();
                if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
                        BigDecimal temp = minPrice;
                        minPrice = maxPrice;
                        maxPrice = temp;
                }

                Specification<Product> spec = ProductSpecification.withFilters(
                                criteria.keyword(),
                                minPrice,
                                maxPrice,
                                criteria.active(),
                                criteria.managerId());

                Page<Product> page = productRepository.findAll(spec, pageable);
                return toPagedProductResponse(page);
        }

        private Manager authenticateActiveManagerFromToken(String token) {
                TokenPayload payload = tokenService.verifyAndParse(token);

                if (!"MANAGER".equalsIgnoreCase(payload.role())) {
                        throw new ManagerNotAuthorizedException(
                                        "Accès réservé aux comptes MANAGER (rôle actuel : " + payload.role() + ")");
                }

                Manager manager = managerRepository.findById(payload.userId())
                                .orElseThrow(() -> new ManagerNotAuthorizedException(
                                                "Compte manager introuvable"));

                if (manager.getStatus() != ManagerStatus.ACTIVE) {
                        throw new ManagerNotAuthorizedException(
                                        "Le compte manager n'est pas actif (statut actuel : " + manager.getStatus()
                                                        + ")");
                }

                return manager;
        }

        private Product findOwnedProduct(UUID productId, UUID managerId) {
                Product product = productRepository.findById(productId)
                                .orElseThrow(() -> new ProductNotFoundException(productId));

                if (!product.getManager().getId().equals(managerId)) {
                        throw new ManagerNotAuthorizedException(
                                        "Vous n'êtes pas le propriétaire de ce produit");
                }

                return product;
        }

        private void applyFields(Product product, ProductWriteRequest request, boolean active) {
                product.setName(request.name().trim());
                product.setDescription(request.description() != null ? request.description().trim() : null);
                product.setPrice(request.price());
                product.setStockQuantity(request.stockQuantity());
                product.setActive(active);
        }

        private Pageable buildPageable(ProductSearchCriteria criteria) {
                int page = criteria.safePage();
                int size = criteria.safeSize(DEFAULT_PAGE_SIZE, MAX_PAGE_SIZE);
                String sortField = ALLOWED_SORT_FIELDS.contains(criteria.sortBy())
                                ? criteria.sortBy()
                                : DEFAULT_SORT_FIELD;
                Sort.Direction direction = "asc".equalsIgnoreCase(criteria.direction())
                                ? Sort.Direction.ASC
                                : Sort.Direction.DESC;

                return PageRequest.of(page, size, Sort.by(direction, sortField));
        }

        private PagedProductResponse toPagedProductResponse(Page<Product> page) {
                List<ProductSummaryResponse> items = page.getContent().stream()
                                .map(this::toProductSummaryResponse)
                                .toList();

                return new PagedProductResponse(
                                items,
                                page.getNumber(),
                                page.getSize(),
                                page.getTotalElements(),
                                page.getTotalPages(),
                                page.hasNext());
        }

        private ProductSummaryResponse toProductSummaryResponse(Product product) {
                return new ProductSummaryResponse(
                                product.getId(),
                                product.getName(),
                                product.getDescription(),
                                product.getPrice(),
                                product.getStockQuantity(),
                                product.getActive(),
                                product.getCreatedAt());
        }

        private ProductResponse toProductResponse(Product product, Manager manager) {
                return new ProductResponse(
                                product.getId(),
                                manager.getId(),
                                manager.getEmail(),
                                product.getName(),
                                product.getDescription(),
                                product.getPrice(),
                                product.getStockQuantity(),
                                product.getActive(),
                                product.getCreatedAt());
        }
}