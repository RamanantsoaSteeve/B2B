package com.example.demo.controller;

import com.example.demo.dto.AuthDto;
import com.example.demo.dto.AuthDto.ManagerResponse;
import com.example.demo.dto.AuthDto.UpdateManagerStatusRequest;
import com.example.demo.dto.CommandeDto.CommandeResponse;
import com.example.demo.dto.CommandeDto.CreateCommandeRequest;
import com.example.demo.dto.CommandeDto.UpdateCommandeStatusRequest;
import com.example.demo.service.CommandeService;
import com.example.demo.service.TokenService;
import com.example.demo.service.ValidatorService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/commandes")
@RequiredArgsConstructor
public class CommandeController {

    private final CommandeService commandeService;
    private final ValidatorService validatorService;
    private final TokenService tokenService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommandeResponse createCommande(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @Valid @RequestBody CreateCommandeRequest request) {
        return commandeService.createCommande(tokenService.extractBearerToken(authorizationHeader), request);
    }

    @GetMapping("/get")
    public List<CommandeResponse> getMyCommandes(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader) {
        return commandeService.getMyCommandes(tokenService.extractBearerToken(authorizationHeader));
    }

    @GetMapping("/{id}")
    public CommandeResponse getCommandeById(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @PathVariable UUID id) {
        return commandeService.getCommandeById(tokenService.extractBearerToken(authorizationHeader), id);
    }

    @PatchMapping("/{id}/status")
    public CommandeResponse updateStatus(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCommandeStatusRequest request) {
        return commandeService.transitionStatus(tokenService.extractBearerToken(authorizationHeader), id,
                request.status());
    }

    @PatchMapping("/{id}/cancel")
    public CommandeResponse cancelCommande(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @PathVariable UUID id) {
        return commandeService.cancelCommande(tokenService.extractBearerToken(authorizationHeader), id);
    }

    @GetMapping("/user")
    public ResponseEntity<AuthDto.CurrentUser> getCurrentUser(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader) {
        String token = tokenService.extractBearerToken(authorizationHeader);
        return ResponseEntity.ok(validatorService.getCurrentUser(token));
    }

    @PatchMapping("/{id}/status/manager")
    public ManagerResponse updateManagerStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateManagerStatusRequest request) {
        return validatorService.updateManagerStatus(id, request.status());
    }
}
