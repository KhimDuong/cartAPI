package com.ShopeeClone.CartAPI.service;

import java.security.Principal;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import com.ShopeeClone.CartAPI.dto.CartItemDto;
import com.ShopeeClone.CartAPI.dto.ProductDto;
import com.ShopeeClone.CartAPI.dto.UserDto;
import com.ShopeeClone.CartAPI.model.Cart;
import com.ShopeeClone.CartAPI.repository.CartRepository;

@Service
@Transactional
public class CartService {

    private final CartRepository cartRepo;
    private final RestTemplate restTemplate;

    // External services base URLs
    private final String AUTH_API = "http://localhost:8081/api/users/current";
    private final String PRODUCT_API_BATCH = "http://localhost:8082/api/products/batch";

    public CartService(CartRepository cartRepo, RestTemplate restTemplate) {
        this.cartRepo = cartRepo;
        this.restTemplate = restTemplate;
    }

    // Helper: fetch userId from AuthenticationAPI
    private Long currentUserId(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        HttpEntity<Void> request = new HttpEntity<>(headers);

        ResponseEntity<UserDto> response = restTemplate.exchange(
            AUTH_API, HttpMethod.GET, request, UserDto.class);

        if (response.getBody() == null) {
            throw new RuntimeException("Failed to fetch user from AuthenticationAPI");
        }
        return response.getBody().getId();
    }

    // Helper: fetch multiple products from ProductAPI
    private List<ProductDto> fetchProducts(List<Long> productIds) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<List<Long>> request = new HttpEntity<>(productIds, headers);

        ResponseEntity<ProductDto[]> response = restTemplate.exchange(
            PRODUCT_API_BATCH, HttpMethod.POST, request, ProductDto[].class);

        if (response.getBody() == null) {
            throw new RuntimeException("Failed to fetch products from ProductAPI");
        }
        return List.of(response.getBody());
    }

    @Transactional(readOnly = true)
    public List<CartItemDto> list(String token) {
        Long uid = currentUserId(token);

        List<Cart> items = cartRepo.findByUserId(uid);
        List<Long> productIds = items.stream().map(Cart::getProductId).toList();

        List<ProductDto> products = fetchProducts(productIds);

        return items.stream().map(c -> {
            ProductDto p = products.stream()
                .filter(prod -> prod.getId().equals(c.getProductId()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Product not found: " + c.getProductId()));

            return new CartItemDto(
                p.getId(),
                p.getName(),
                p.getImageUrl(),
                p.getPrice().doubleValue(),
                c.getQuantity()
            );
        }).collect(Collectors.toList());
    }

    public CartItemDto add(String token, Long productId, Integer qty) {
        int q = (qty == null || qty < 1) ? 1 : qty;
        Long uid = currentUserId(token);

        // fetch product from ProductAPI
        List<ProductDto> products = fetchProducts(List.of(productId));
        ProductDto p = products.get(0);

        Cart item = cartRepo.findByUserIdAndProductId(uid, productId)
            .map(ci -> { ci.setQuantity(ci.getQuantity() + q); return ci; })
            .orElseGet(() -> {
                Cart ci = new Cart();
                ci.setUserId(uid);
                ci.setProductId(productId);
                ci.setQuantity(q);
                return ci;
            });

        Cart saved = cartRepo.save(item);

        return new CartItemDto(p.getId(), p.getName(), p.getImageUrl(), p.getPrice().doubleValue(), saved.getQuantity());
    }

    public CartItemDto updateQty(String token, Long productId, Integer qty) {
        int q = (qty == null || qty < 1) ? 1 : qty;
        Long uid = currentUserId(token);

        Cart item = cartRepo.findByUserIdAndProductId(uid, productId)
            .orElseThrow(() -> new RuntimeException("Not in cart"));

        item.setQuantity(q);
        cartRepo.save(item);

        // fetch product info
        List<ProductDto> products = fetchProducts(List.of(productId));
        ProductDto p = products.get(0);

        return new CartItemDto(p.getId(), p.getName(), p.getImageUrl(), p.getPrice().doubleValue(), item.getQuantity());
    }

    public void remove(String token, Long productId) {
        Long uid = currentUserId(token);
        cartRepo.deleteByUserIdAndProductId(uid, productId);
    }

    public void clear(String token) {
        Long uid = currentUserId(token);
        cartRepo.deleteByUserId(uid);
    }
}
