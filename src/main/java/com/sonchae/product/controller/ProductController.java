package com.sonchae.product.controller;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.security.LoginUser;
import com.sonchae.product.controller.dto.request.ProductCountRequest;
import com.sonchae.product.controller.dto.request.ProductSearchRequest;
import com.sonchae.product.controller.dto.request.ProductSuggestionRequest;
import com.sonchae.product.controller.dto.response.BestSellersResponse;
import com.sonchae.product.controller.dto.response.ProductCountResponse;
import com.sonchae.product.controller.dto.response.ProductDetailResponse;
import com.sonchae.product.controller.dto.response.ProductSuggestionResponse;
import com.sonchae.product.controller.dto.response.ProductSummaryResponse;
import com.sonchae.product.controller.specification.ProductSpecification;
import com.sonchae.product.service.BestSellerService;
import com.sonchae.product.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController implements ProductSpecification {

    private final ProductService productService;
    private final BestSellerService bestSellerService;

    @GetMapping
    public ResponseEntity<CursorResponse<ProductSummaryResponse>> getProducts(
            @LoginUser Long userId,
            @ParameterObject @Valid @ModelAttribute ProductSearchRequest request) {
        return ResponseEntity.ok(productService.search(userId, request));
    }

    @GetMapping("/count")
    public ResponseEntity<ProductCountResponse> getProductCount(
            @ParameterObject @Valid @ModelAttribute ProductCountRequest request) {
        return ResponseEntity.ok(productService.count(request));
    }

    @GetMapping("/suggestions")
    public ResponseEntity<List<ProductSuggestionResponse>> getSuggestions(
            @ParameterObject @Valid @ModelAttribute ProductSuggestionRequest request) {
        return ResponseEntity.ok(productService.suggest(request));
    }

    @GetMapping("/best-sellers")
    public ResponseEntity<BestSellersResponse> getBestSellers() {
        return ResponseEntity.ok(bestSellerService.getBestSellers());
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductDetailResponse> getProduct(@PathVariable Long productId) {
        return ResponseEntity.ok(productService.getProduct(productId));
    }
}
