package com.example.cart.controller;

import com.example.cart.dto.AddCartItemRequest;
import com.example.cart.dto.CartResponse;
import com.example.cart.dto.ProductResponse;
import com.example.cart.service.CartService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping("/carts")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse createCart() {
        return cartService.createCart();
    }

    @GetMapping("/carts/{cartId}")
    public CartResponse findCart(@PathVariable Long cartId) {
        return cartService.findById(cartId);
    }

    @PostMapping("/carts/{cartId}/items")
    public CartResponse addItem(@PathVariable Long cartId, @RequestBody AddCartItemRequest request) {
        return cartService.addItem(cartId, request);
    }

    @GetMapping("/products/{productId}")
    public ProductResponse findProductUsingCache(@PathVariable Long productId) {
        return cartService.findProductUsingCache(productId);
    }
}
