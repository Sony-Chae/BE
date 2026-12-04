package com.sonchae.search.controller;

import com.sonchae.search.controller.dto.response.PopularSearchesResponse;
import com.sonchae.search.controller.specification.PopularSearchSpecification;
import com.sonchae.search.service.PopularSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/popular-searches")
@RequiredArgsConstructor
public class PopularSearchController implements PopularSearchSpecification {

    private final PopularSearchService popularSearchService;

    @GetMapping
    public ResponseEntity<PopularSearchesResponse> getPopularSearches() {
        return ResponseEntity.ok(popularSearchService.getPopularSearches());
    }
}
