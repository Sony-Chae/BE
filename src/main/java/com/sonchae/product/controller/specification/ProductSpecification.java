package com.sonchae.product.controller.specification;

import com.sonchae.global.common.PageResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.product.controller.dto.request.ProductSearchRequest;
import com.sonchae.product.controller.dto.response.ProductDetailResponse;
import com.sonchae.product.controller.dto.response.ProductSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "상품", description = "상품 목록·상세 조회 API")
public interface ProductSpecification {

    @Operation(summary = "상품 목록 조회",
            description = "카테고리·식품/축산물 구분·상품명 검색어로 필터링하고 정렬, 페이징(offset)합니다. 모든 조건은 선택입니다.\n\n"
                    + "- categoryId: 대분류 id(1~11)면 하위 소분류 전체, 소분류 id(101~)면 해당 소분류만 조회 "
                    + "(GET /api/categories 로 id 확인)\n"
                    + "- productGb: 식품 / 축산물\n"
                    + "- keyword: 상품명 부분 일치\n"
                    + "- sort: LATEST(기본), PRICE_ASC, PRICE_DESC, NAME\n"
                    + "- page: 0부터 시작, size: 1~100 (기본 20)\n\n"
                    + "가격·재고는 HACCP 원본 데이터에 없어 생성한 더미 값입니다. 재고 0 이면 soldOut=true.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "검색 조건 오류 (size 범위, productGb·sort 값 등)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 카테고리 (CATEGORY404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<PageResponse<ProductSummaryResponse>> getProducts(ProductSearchRequest request);

    @Operation(summary = "상품 상세 조회",
            description = "원재료·알레르기·영양성분·제조원 등 상품 상세 정보와 소분류/대분류 카테고리를 함께 반환합니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "productId 형식 오류",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 상품 (PRODUCT404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<ProductDetailResponse> getProduct(@Parameter(description = "상품 id", example = "20602") Long productId);
}
