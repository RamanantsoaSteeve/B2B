package com.example.demo.controller;

import com.example.demo.dto.ProductDto.CreateProductRequest;
import com.example.demo.dto.ProductDto.DeactivateProductRequest;
import com.example.demo.dto.ProductDto.PagedProductResponse;
import com.example.demo.dto.ProductDto.ProductResponse;
import com.example.demo.dto.ProductDto.ProductSearchCriteria;
import com.example.demo.dto.ProductDto.UpdateProductRequest;
import com.example.demo.service.ProductService;
import com.example.demo.service.TokenService;

import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final TokenService tokenService;

    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @Valid @RequestBody CreateProductRequest request) {
        return productService.createProduct(tokenService.extractBearerToken(authorizationHeader), request);
    }

    @PutMapping("/{id}")
    public ProductResponse updateProduct(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateProductRequest request) {
        return productService.updateProduct(tokenService.extractBearerToken(authorizationHeader), id, request);
    }

    @PatchMapping("/{id}/deactivate")
    public ProductResponse deactivateProduct(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) DeactivateProductRequest request) {
        return productService.deactivateProduct(tokenService.extractBearerToken(authorizationHeader), id, request);
    }

    @GetMapping
    public PagedProductResponse searchProducts(@Valid @ModelAttribute ProductSearchCriteria criteria) {
        return productService.searchProducts(criteria);
    }

}