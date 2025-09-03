package com.ShopeeClone.CartAPI.dto;

import lombok.Data;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor   // generates constructor with all fields
@NoArgsConstructor    // generates empty constructor
public class CartItemDto {
    private Long productId;
    private String name;
    private String imageUrl;
    private Double price;
    private Integer quantity;
}