package com.sonchae.search.controller.specification;

import com.sonchae.search.controller.dto.response.PopularSearchesResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "인기 검색어", description = "많이 찾는 검색어 순위 API")
public interface PopularSearchSpecification {

    @Operation(summary = "인기 검색어 조회",
            description = "최근 24시간 동안 많이 검색된 검색어를 최대 10개 반환합니다. 로그인 없이 조회할 수 있습니다.\n\n"
                    + "- 집계 대상: 로그인 회원이 GET /api/products 를 keyword 와 함께 첫 페이지로 조회했고 결과가 1건 이상인 검색\n"
                    + "- 같은 회원의 같은 검색어는 1시간에 1번만 셉니다 (도배 방지)\n"
                    + "- 1시간 단위로 세고 최근 24시간을 합산합니다. 한 시간이 지날 때마다 가장 오래된 1시간이 빠집니다\n"
                    + "- 순위는 5분마다 다시 계산되며, 그 시각이 updatedAt 입니다")
    @ApiResponse(responseCode = "200", description = "성공")
    ResponseEntity<PopularSearchesResponse> getPopularSearches();
}
