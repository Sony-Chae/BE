package com.sonchae.allergen.controller;

import com.sonchae.allergen.controller.dto.request.UserDietUpdateRequest;
import com.sonchae.allergen.controller.dto.response.UserDietResponse;
import com.sonchae.allergen.controller.specification.UserDietSpecification;
import com.sonchae.allergen.service.UserDietService;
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
@RequestMapping("/api/users/me/diet")
@RequiredArgsConstructor
public class UserDietController implements UserDietSpecification {

    private final UserDietService userDietService;

    @GetMapping
    public ResponseEntity<UserDietResponse> getMyDiet(@LoginUser Long userId) {
        return ResponseEntity.ok(userDietService.get(userId));
    }

    @PutMapping
    public ResponseEntity<UserDietResponse> updateMyDiet(@LoginUser Long userId, @Valid @RequestBody UserDietUpdateRequest request) {
        return ResponseEntity.ok(userDietService.update(userId, request));
    }
}
