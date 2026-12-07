package com.example.demo.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.dto.AuthDto;
import com.example.demo.dto.AuthDto.ClientResponse;
import com.example.demo.dto.AuthDto.ManagerResponse;
import com.example.demo.entity.Client;
import com.example.demo.entity.Manager;
import com.example.demo.entity.ManagerStatus;
import com.example.demo.exception.auth.WeakPasswordException;
import com.example.demo.repository.ClientRepository;
import com.example.demo.repository.ManagerRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.service.TokenService.TokenPayload;

import lombok.RequiredArgsConstructor;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ValidatorService {

    private final ManagerRepository managerRepository;
    private final TokenService tokenService;
    private final ClientRepository clientRepository;
    private final ProductRepository productRepository;

    private static final Pattern STRONG_PASSWORD_PATTERN = Pattern
            .compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&._-]).{8,100}$");

    public void validate(String normalizedEmail, String rawPassword) {
        if (rawPassword == null || !STRONG_PASSWORD_PATTERN.matcher(rawPassword).matches()) {
            throw new WeakPasswordException(
                    "Mot de passe trop faible : 8 caractères minimum, 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial");
        }

        int atIndex = normalizedEmail.indexOf('@');
        if (atIndex > 0) {
            String localPart = normalizedEmail.substring(0, atIndex).toLowerCase(Locale.ROOT);
            if (!localPart.isBlank() && rawPassword.toLowerCase(Locale.ROOT).contains(localPart)) {
                throw new WeakPasswordException("Le mot de passe ne doit pas contenir la partie locale de l'email");
            }
        }
    }

    @Transactional(readOnly = true)
    public AuthDto.CurrentUser getCurrentUser(String token) {
        TokenPayload payload = tokenService.verifyAndParse(token);

        if ("MANAGER".equalsIgnoreCase(payload.role())) {
            Manager manager = managerRepository.findById(payload.userId())
                    .orElseThrow(() -> new IllegalArgumentException("Manager introuvable"));
            return toManagerResponse(manager); // contient notamment `status` (`PENDING` ou `ACTIVE`)
        }

        if ("CLIENT".equalsIgnoreCase(payload.role())) {
            Client client = clientRepository.findById(payload.userId())
                    .orElseThrow(() -> new IllegalArgumentException("Client introuvable"));
            return toClientResponse(client);
        }

        throw new IllegalArgumentException("Rôle utilisateur inconnu : " + payload.role());
    }

    @Transactional
    public ManagerResponse updateManagerStatus(UUID managerId, ManagerStatus newStatus) {
        Manager manager = managerRepository.findById(managerId)
                .orElseThrow(() -> new IllegalArgumentException("Manager introuvable : " + managerId));

        manager.setStatus(newStatus);
        Manager saved = managerRepository.save(manager);
        return toManagerResponse(saved);
    }

    private ManagerResponse toManagerResponse(Manager manager) {
        int catalogSize = (int) productRepository.countByManagerId(manager.getId());
        return new ManagerResponse(
                manager.getId(),
                manager.getFullName(),
                manager.getEmail(),
                manager.getPersonalPhone(),
                manager.getServiceName(),
                manager.getLocation(),
                manager.getCountry(),
                manager.getStatus(),
                catalogSize,
                manager.getCreatedAt());
    }

    private ClientResponse toClientResponse(Client client) {
        int commandesCount = client.getCommandes() != null ? client.getCommandes().size() : 0;
        return new ClientResponse(
                client.getId(),
                client.getFullName(),
                client.getEmail(),
                "LOCAL",
                false,
                commandesCount,
                client.getCreatedAt());
    }
}