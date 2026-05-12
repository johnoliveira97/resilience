package com.example.cart.service;

import com.example.cart.dto.AddCartItemRequest;
import com.example.cart.dto.CartItemResponse;
import com.example.cart.dto.CartResponse;
import com.example.cart.dto.ProductResponse;
import com.example.cart.entity.Cart;
import com.example.cart.entity.CartItem;
import com.example.cart.repository.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final ProductCacheService productCacheService;

    public CartService(CartRepository cartRepository, ProductCacheService productCacheService) {
        this.cartRepository = cartRepository;
        this.productCacheService = productCacheService;
    }

    @Transactional
    public CartResponse createCart() {
        Cart cart = cartRepository.save(new Cart());
        return toResponse(cart);
    }

    @Transactional(readOnly = true)
    public CartResponse findById(Long cartId) {
        Cart cart = findCartWithItems(cartId);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse addItem(Long cartId, AddCartItemRequest request) {
        if (request.quantity() == null || request.quantity() <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero.");
        }

        Cart cart = findCartWithItems(cartId);
        ProductResponse product = productCacheService.findById(request.productId());

        CartItem existingItem = cart.getItems().stream()
                .filter(item -> item.getProductId().equals(request.productId()))
                .findFirst()
                .orElse(null);

        if (existingItem != null) {
            existingItem.increaseQuantity(request.quantity());
        } else {
            CartItem item = new CartItem();
            item.setProductId(product.id());
            item.setProductName(product.name());
            item.setUnitPrice(product.price());
            item.setQuantity(request.quantity());
            cart.addItem(item);
        }

        Cart savedCart = cartRepository.save(cart);

        // Refresh Ahead: após incluir item no carrinho, atualiza o cache do produto em segundo plano.
        productCacheService.refreshAhead(request.productId());

        return toResponse(savedCart);
    }

    @Transactional(readOnly = true)
    public ProductResponse findProductUsingCache(Long productId) {
        return productCacheService.findById(productId);
    }

    private Cart findCartWithItems(Long cartId) {
        return cartRepository.findWithItemsById(cartId)
                .orElseThrow(() -> new IllegalArgumentException("Carrinho não encontrado: " + cartId));
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream()
                .map(this::toItemResponse)
                .toList();

        BigDecimal total = items.stream()
                .map(CartItemResponse::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(cart.getId(), items, total);
    }

    private CartItemResponse toItemResponse(CartItem item) {
        BigDecimal subtotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(
                item.getId(),
                item.getProductId(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                subtotal
        );
    }
}
