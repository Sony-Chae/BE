package com.sonchae.aicart.controller;

import com.sonchae.aicart.controller.dto.request.IngredientCandidateSearchRequest;
import com.sonchae.aicart.controller.dto.response.IngredientCandidatesResponse;
import com.sonchae.aicart.controller.specification.IngredientCandidateSpecification;
import com.sonchae.aicart.service.IngredientCandidateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ingredient-candidates")
@RequiredArgsConstructor
public class IngredientCandidateController implements IngredientCandidateSpecification {

    private final IngredientCandidateService ingredientCandidateService;

    @GetMapping
    public ResponseEntity<IngredientCandidatesResponse> getIngredientCandidates(
            @ParameterObject @Valid @ModelAttribute IngredientCandidateSearchRequest request) {
        return ResponseEntity.ok(ingredientCandidateService.search(request));
    }
}
