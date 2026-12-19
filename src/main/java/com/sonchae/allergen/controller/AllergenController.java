package com.sonchae.allergen.controller;

import com.sonchae.allergen.controller.dto.response.AllergensResponse;
import com.sonchae.allergen.controller.specification.AllergenSpecification;
import com.sonchae.allergen.service.AllergenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/allergens")
@RequiredArgsConstructor
public class AllergenController implements AllergenSpecification {

    private final AllergenService allergenService;

    @GetMapping
    public ResponseEntity<AllergensResponse> getAllergens() {
        return ResponseEntity.ok(allergenService.getAllergens());
    }
}
