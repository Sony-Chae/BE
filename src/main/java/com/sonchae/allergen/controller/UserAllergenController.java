package com.sonchae.allergen.controller;

import com.sonchae.allergen.controller.dto.request.UserAllergensUpdateRequest;
import com.sonchae.allergen.controller.dto.response.UserAllergensResponse;
import com.sonchae.allergen.controller.specification.UserAllergenSpecification;
import com.sonchae.allergen.service.UserAllergenService;
import com.sonchae.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/allergens")
@RequiredArgsConstructor
public class UserAllergenController implements UserAllergenSpecification {

    private final UserAllergenService userAllergenService;

    @GetMapping
    public ResponseEntity<UserAllergensResponse> getMyAllergens(@LoginUser Long userId) {
        return ResponseEntity.ok(userAllergenService.get(userId));
    }

    @PutMapping
    public ResponseEntity<UserAllergensResponse> updateMyAllergens(@LoginUser Long userId,
                                                                   @Valid @RequestBody UserAllergensUpdateRequest request) {
        return ResponseEntity.ok(userAllergenService.replace(userId, request));
    }
}
