package com.example.demo.repository;

import com.example.demo.entity.Commande;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandeRepository extends JpaRepository<Commande, UUID> {
    List<Commande> findByClientId(UUID clientId);

    @EntityGraph(attributePaths = { "items", "items.product", "client" })
    Optional<Commande> findWithItemsById(UUID id);

    @EntityGraph(attributePaths = { "items", "items.product" })
    List<Commande> findAllByClientIdOrderByCreatedAtDesc(UUID clientId);
}
