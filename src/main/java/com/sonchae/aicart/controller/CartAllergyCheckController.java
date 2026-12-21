package com.sonchae.aicart.controller;

import com.sonchae.aicart.controller.dto.response.CartAllergyCheckResponse;
import com.sonchae.aicart.controller.specification.CartAllergyCheckSpecification;
import com.sonchae.aicart.service.CartAllergyCheckService;
import com.sonchae.global.security.LoginUser;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai-cart/cart-check")
@RequiredArgsConstructor
public class CartAllergyCheckController implements CartAllergyCheckSpecification {

    private final CartAllergyCheckService cartAllergyCheckService;

    @GetMapping
    public ResponseEntity<CartAllergyCheckResponse> checkCartAllergies(@LoginUser Long userId,
                                                                       @RequestParam(required = false) List<Long> cartItemIds,
                                                                       @RequestParam(required = false) List<Long> allergenIds) {
        return ResponseEntity.ok(cartAllergyCheckService.check(userId, cartItemIds, allergenIds));
    }
}
