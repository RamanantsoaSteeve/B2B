package com.example.demo.mapper;

import com.example.demo.dto.AuthDto.ClientResponse;
import com.example.demo.dto.AuthDto.ManagerResponse;
import com.example.demo.entity.Client;
import com.example.demo.entity.Manager;
import com.example.demo.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthMapper {

    private final ProductRepository productRepository;

    public ManagerResponse toManagerResponse(Manager manager) {
        int productCount = manager.getId() != null
                ? Math.toIntExact(productRepository.countByManagerId(manager.getId()))
                : 0;

        return new ManagerResponse(
                manager.getId(),
                manager.getFullName(),
                manager.getEmail(),
                manager.getPersonalPhone(),
                manager.getServiceName(),
                manager.getLocation(),
                manager.getCountry(),
                manager.getStatus(),
                productCount,
                manager.getCreatedAt());
    }

    public ClientResponse toClientResponse(Client client, boolean isNewClient) {
        return new ClientResponse(
                client.getId(),
                client.getFullName(),
                client.getEmail(),
                "LOCAL",
                isNewClient,
                client.getCommandes() != null ? client.getCommandes().size() : 0,
                client.getCreatedAt());
    }
}