package com.sonchae.aicart.controller;

import com.sonchae.aicart.controller.dto.request.MenuIngredientCandidateRequest;
import com.sonchae.aicart.controller.dto.request.MenuIngredientsRequest;
import com.sonchae.aicart.controller.dto.response.IngredientCandidatesResponse;
import com.sonchae.aicart.controller.dto.response.MenuIngredientsResponse;
import com.sonchae.aicart.controller.specification.MenuIngredientSpecification;
import com.sonchae.aicart.service.IngredientCandidateService;
import com.sonchae.aicart.service.MenuIngredientService;
import jakarta.validation.Valid;
import com.sonchae.global.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai-cart/menu-ingredients")
@RequiredArgsConstructor
public class MenuIngredientController implements MenuIngredientSpecification {

    private final MenuIngredientService menuIngredientService;
    private final IngredientCandidateService ingredientCandidateService;

    @GetMapping
    public ResponseEntity<MenuIngredientsResponse> getMenuIngredients(
            @ParameterObject @Valid @ModelAttribute MenuIngredientsRequest request) {
        return ResponseEntity.ok(menuIngredientService.getMenuIngredients(request));
    }

    @GetMapping("/{menuIngredientId}/candidates")
    public ResponseEntity<IngredientCandidatesResponse> getMenuIngredientCandidates(
            @LoginUser Long userId,
            @PathVariable Long menuIngredientId,
            @ParameterObject @Valid @ModelAttribute MenuIngredientCandidateRequest request) {
        return ResponseEntity.ok(ingredientCandidateService.searchForMenuIngredient(userId, menuIngredientId, request));
    }
}
