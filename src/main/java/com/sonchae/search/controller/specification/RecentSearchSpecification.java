package com.sonchae.search.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.search.controller.dto.request.RecentSearchDeleteRequest;
import com.sonchae.search.controller.dto.response.RecentSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;

@Tag(name = "최근 검색어", description = "내 최근 검색어 조회·삭제 API (인증 필요)")
public interface RecentSearchSpecification {

    @Operation(summary = "최근 검색어 조회",
            description = "최근 검색어를 최신순으로 최대 6개 반환합니다. 6개를 넘으면 가장 오래된 것부터 지워집니다.\n\n"
                    + "- 저장은 별도 API 없이, 로그인 상태에서 GET /api/products 를 keyword 와 함께 첫 페이지(cursor 없음)로 "
                    + "호출할 때 자동으로 됩니다. 검색 결과가 0건이면 저장하지 않습니다\n"
                    + "- 같은 검색어를 다시 검색하면 맨 앞으로 올라갑니다 (중복 없음)\n"
                    + "- 앞뒤·연속 공백은 정리해서 저장합니다\n"
                    + "- 마지막 검색 후 30일이 지나면 전체가 만료됩니다\n"
                    + "- 없으면 빈 배열")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "401", description = "인증 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<List<RecentSearchResponse>> getRecentSearches(@Parameter(hidden = true) Long userId);

    @Operation(summary = "최근 검색어 1개 삭제",
            description = "keyword 쿼리 파라미터로 지정한 검색어를 지웁니다. 없는 검색어여도 204 입니다.\n\n"
                    + "검색어에 / 등이 들어갈 수 있어 경로 변수 대신 쿼리 파라미터로 받습니다.")
    @ApiResponse(responseCode = "204", description = "삭제 성공")
    @ApiResponse(responseCode = "400", description = "keyword 누락·빈 값·50자 초과",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "인증 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> deleteRecentSearch(@Parameter(hidden = true) Long userId, RecentSearchDeleteRequest request);

    @Operation(summary = "최근 검색어 전체 삭제",
            description = "keyword 파라미터 없이 호출하면 전체를 지웁니다.")
    @ApiResponse(responseCode = "204", description = "삭제 성공")
    @ApiResponse(responseCode = "401", description = "인증 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> deleteAllRecentSearches(@Parameter(hidden = true) Long userId);
}
