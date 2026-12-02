package com.sonchae.cart.controller;

import com.sonchae.cart.controller.dto.request.CartItemAddRequest;
import com.sonchae.cart.controller.dto.request.CartItemQuantityRequest;
import com.sonchae.cart.controller.dto.response.CartItemResponse;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.cart.controller.specification.CartSpecification;
import com.sonchae.cart.service.CartService;
import com.sonchae.global.security.LoginUser;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController implements CartSpecification {

    private final CartService cartService;

    @PostMapping("/items")
    public ResponseEntity<CartItemResponse> addCartItem(@LoginUser Long userId,
                                                        @Valid @RequestBody CartItemAddRequest request) {
        CartItemResponse response = cartService.add(userId, request);
        return ResponseEntity.created(URI.create("/api/cart/items/" + response.cartItemId())).body(response);
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(@LoginUser Long userId) {
        return ResponseEntity.ok(cartService.getCart(userId));
    }

    @PatchMapping("/items/{cartItemId}")
    public ResponseEntity<CartItemResponse> changeCartItemQuantity(
            @LoginUser Long userId,
            @PathVariable Long cartItemId,
            @Valid @RequestBody CartItemQuantityRequest request) {
        return ResponseEntity.ok(cartService.changeQuantity(userId, cartItemId, request));
    }

    @DeleteMapping("/items/{cartItemId}")
    public ResponseEntity<Void> removeCartItem(@LoginUser Long userId, @PathVariable Long cartItemId) {
        cartService.remove(userId, cartItemId);
        return ResponseEntity.noContent().build();
    }
}
