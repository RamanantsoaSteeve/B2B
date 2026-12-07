package com.example.demo.repository;

import com.example.demo.entity.Product;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository
        extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {
    long countByManagerId(UUID managerId);

    List<Product> findByManagerId(UUID managerId);

    @EntityGraph(attributePaths = "manager")
    Optional<Product> findByIdAndManagerId(UUID id, UUID managerId);

    boolean existsByManagerIdAndNameIgnoreCase(UUID managerId, String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") UUID id);
}