package com.example.demo.service;

import com.example.demo.dto.AuthDto.ClientAuthResponse;
import com.example.demo.dto.AuthDto.ManagerAuthResponse;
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

import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final ManagerRepository managerRepository;
    private final ClientRepository clientRepository;
    private final PasswordEncoder passwordEncoder;
    private final ValidatorService validatorService;
    private final AuthMapper authMapper;
    private final TokenService tokenService;

    @Transactional
    public ManagerAuthResponse registerManager(RegisterManagerRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        validateRegistration(normalizedEmail, request.password());

        Manager manager = new Manager(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.personalPhone().trim(),
                request.serviceName().trim(),
                request.location().trim(),
                request.country().trim(),
                ManagerStatus.PENDING);

        Manager savedManager = managerRepository.save(manager);
        TokenInfo tokenInfo = buildTokenInfo(savedManager.getId(), savedManager.getEmail(), "MANAGER");

        return new ManagerAuthResponse(authMapper.toManagerResponse(savedManager), tokenInfo);
    }

    @Transactional
    public ClientAuthResponse registerClient(RegisterClientRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        validateRegistration(normalizedEmail, request.password());

        Client client = new Client(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()));

        Client savedClient = clientRepository.save(client);
        TokenInfo tokenInfo = buildTokenInfo(savedClient.getId(), savedClient.getEmail(), "CLIENT");

        return new ClientAuthResponse(authMapper.toClientResponse(savedClient, true), tokenInfo);
    }

    private TokenInfo buildTokenInfo(UUID userId, String email, String role) {
        IssuedToken issued = tokenService.issueToken(userId, email, role);
        return new TokenInfo(issued.token(), "Bearer", issued.expiresAt());
    }

    private void validateRegistration(String normalizedEmail, String rawPassword) {
        if (appUserRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }
        validatorService.validate(normalizedEmail, rawPassword);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

}