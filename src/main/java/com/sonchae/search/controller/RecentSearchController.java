package com.sonchae.search.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.search.controller.dto.request.RecentSearchDeleteRequest;
import com.sonchae.search.controller.dto.response.RecentSearchResponse;
import com.sonchae.search.controller.specification.RecentSearchSpecification;
import com.sonchae.search.service.RecentSearchService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/recent-searches")
@RequiredArgsConstructor
public class RecentSearchController implements RecentSearchSpecification {

    private final RecentSearchService recentSearchService;

    @GetMapping
    public ResponseEntity<List<RecentSearchResponse>> getRecentSearches(@LoginUser Long userId) {
        return ResponseEntity.ok(recentSearchService.getRecentSearches(userId));
    }

    // keyword 파라미터가 있으면 1개 삭제 (빈 값이면 @NotBlank 로 400 — 전체 삭제로 넘어가지 않는다)
    @DeleteMapping(params = "keyword")
    public ResponseEntity<Void> deleteRecentSearch(@LoginUser Long userId,
                                                   @ParameterObject @Valid @ModelAttribute RecentSearchDeleteRequest request) {
        recentSearchService.delete(userId, request.keyword());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping(params = "!keyword")
    public ResponseEntity<Void> deleteAllRecentSearches(@LoginUser Long userId) {
        recentSearchService.deleteAll(userId);
        return ResponseEntity.noContent().build();
    }
}
