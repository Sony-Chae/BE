package com.sonchae.stock.controller;

import com.sonchae.stock.controller.dto.request.RestockRequest;
import com.sonchae.stock.controller.dto.response.RestockResponse;
import com.sonchae.stock.controller.specification.AdminStockSpecification;
import com.sonchae.stock.service.RestockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/products/{productId}/restocks")
@RequiredArgsConstructor
public class AdminStockController implements AdminStockSpecification {

    private final RestockService restockService;

    @PostMapping
    public ResponseEntity<RestockResponse> restock(@PathVariable Long productId,
                                                   @Valid @RequestBody RestockRequest request) {
        RestockResponse response = restockService.restock(productId, request.quantity());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
