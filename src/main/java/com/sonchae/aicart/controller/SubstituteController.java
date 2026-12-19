package com.sonchae.aicart.controller;

import com.sonchae.aicart.controller.dto.request.SubstitutesRequest;
import com.sonchae.aicart.controller.dto.response.SubstitutesResponse;
import com.sonchae.aicart.controller.specification.SubstituteSpecification;
import com.sonchae.aicart.service.SubstituteService;
import com.sonchae.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai-cart/substitutes")
@RequiredArgsConstructor
public class SubstituteController implements SubstituteSpecification {

    private final SubstituteService substituteService;

    @GetMapping
    public ResponseEntity<SubstitutesResponse> getSubstitutes(@LoginUser Long userId,
                                                              @ParameterObject @Valid @ModelAttribute SubstitutesRequest request) {
        return ResponseEntity.ok(substituteService.getSubstitutes(userId, request));
    }
}
