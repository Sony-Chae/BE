package com.sonchae.aicart.controller;

import com.sonchae.aicart.controller.dto.response.CartAllergyCheckResponse;
import com.sonchae.aicart.controller.specification.CartAllergyCheckSpecification;
import com.sonchae.aicart.service.CartAllergyCheckService;
import com.sonchae.global.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai-cart/cart-check")
@RequiredArgsConstructor
public class CartAllergyCheckController implements CartAllergyCheckSpecification {

    private final CartAllergyCheckService cartAllergyCheckService;

    @GetMapping
    public ResponseEntity<CartAllergyCheckResponse> checkCartAllergies(@LoginUser Long userId) {
        return ResponseEntity.ok(cartAllergyCheckService.check(userId));
    }
}
