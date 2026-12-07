package com.example.demo.controller;

import com.example.demo.dto.AuthDto.ClientAuthResponse;
import com.example.demo.dto.AuthDto.ManagerAuthResponse;
import com.example.demo.dto.AuthDto.RegisterClientRequest;
import com.example.demo.dto.AuthDto.RegisterManagerRequest;
import com.example.demo.service.AuthService;
import jakarta.validation.Valid;
import java.net.URI;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/register")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/manager")
    public ResponseEntity<ManagerAuthResponse> registerManager(@Valid @RequestBody RegisterManagerRequest request) {
        ManagerAuthResponse created = authService.registerManager(request);
        return ResponseEntity
                .created(URI.create("/api/managers/" + created.manager().id()))
                .body(created);
    }

    @PostMapping("/client")
    public ResponseEntity<ClientAuthResponse> registerClient(@Valid @RequestBody RegisterClientRequest request) {
        ClientAuthResponse created = authService.registerClient(request);
        return ResponseEntity
                .created(URI.create("/api/clients/" + created.client().id()))
                .body(created);
    }

}