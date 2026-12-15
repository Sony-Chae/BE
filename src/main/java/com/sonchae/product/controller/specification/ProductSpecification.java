package com.sonchae.product.controller.specification;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.product.controller.dto.request.ProductCountRequest;
import com.sonchae.product.controller.dto.request.ProductSearchRequest;
import com.sonchae.product.controller.dto.request.ProductSuggestionRequest;
import com.sonchae.product.controller.dto.response.BestSellersResponse;
import com.sonchae.product.controller.dto.response.ProductCountResponse;
import com.sonchae.product.controller.dto.response.ProductDetailResponse;
import com.sonchae.product.controller.dto.response.ProductSuggestionResponse;
import com.sonchae.product.controller.dto.response.ProductSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;

@Tag(name = "상품", description = "상품 목록·상세 조회 API")
public interface ProductSpecification {

    @Operation(summary = "상품 목록 조회 (무한스크롤)",
            description = "카테고리·식품/축산물 구분·상품명 검색어로 필터링하고 정렬해서 커서 기반으로 이어 조회합니다. 모든 조건은 선택입니다.\n\n"
                    + "- categoryId: 대분류 id(1~11)면 하위 소분류 전체, 소분류 id(101~)면 해당 소분류만 조회 "
                    + "(GET /api/categories 로 id 확인)\n"
                    + "- productGb: 식품 / 축산물\n"
                    + "- keyword: 상품명 부분 일치. 로그인 상태로 첫 페이지(cursor 없음)를 조회했고 결과가 1건 이상이면 최근 검색어에 저장되고 인기 검색어에 집계됩니다\n"
                    + "- includeSoldOut: 기본 false → 품절(재고 0) 상품 제외. true 면 포함하고 soldOut=true 로 표시\n"
                    + "- discountOnly: true 면 할인 중인 상품만\n"
                    + "- sort: LATEST(기본), PRICE_ASC, PRICE_DESC (할인 중이면 할인가 기준), NAME\n"
                    + "- cursor: 첫 요청은 비우고, 이후에는 직전 응답의 nextCursor 를 그대로 넘긴다. "
                    + "hasNext=false 면 마지막 페이지. 필터·정렬을 바꾸면 cursor 를 비우고 처음부터 요청한다.\n"
                    + "- size: 1~100 (기본 20)\n\n"
                    + "총 개수는 GET /api/products/count 로 따로 조회합니다 (스크롤마다 COUNT 를 돌리지 않기 위해).\n\n"
                    + "할인: 3일마다 재고 있는 상품 3,000개가 10~20% 무작위로 할인됩니다. 할인 중이면 discountRate·discountedPrice "
                    + "(1의 자리 반올림)가 채워지고, 아니면 null 입니다.\n\n"
                    + "가격·재고는 HACCP 원본 데이터에 없어 생성한 더미 값입니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "검색 조건 오류 (size 범위, productGb·sort 값 등), "
            + "cursor 형식 오류·정렬 불일치 (PRODUCT400-INVALID_CURSOR)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 카테고리 (CATEGORY404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CursorResponse<ProductSummaryResponse>> getProducts(@Parameter(hidden = true) Long userId,
                                                                       ProductSearchRequest request);

    @Operation(summary = "상품 개수 조회",
            description = "목록 조회와 같은 필터(categoryId, productGb, keyword, includeSoldOut, discountOnly)에 맞는 상품 총 개수를 반환합니다. "
                    + "\"총 N개\" 표시용으로, 필터가 바뀔 때만 호출하면 됩니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "검색 조건 오류 (productGb 값, keyword 길이 등)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 카테고리 (CATEGORY404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<ProductCountResponse> getProductCount(ProductCountRequest request);

    @Operation(summary = "검색어 자동완성",
            description = "입력 중인 검색어가 상품명에 들어간 상품을 (상품명, 소분류 카테고리) 단위로 최대 5개 반환합니다.\n\n"
                    + "- 품절 상품 제외, 같은 소분류의 같은 이름은 1건으로 합침\n"
                    + "- 입력어로 시작하는 이름 먼저, 그다음 짧은 이름 순\n"
                    + "- 프론트에서 디바운스(200~300ms) 후 호출하고, 항목을 고르면 name 으로 GET /api/products?keyword= 검색\n"
                    + "- 최근 검색어에는 저장하지 않습니다\n"
                    + "- 결과가 없으면 빈 배열")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "keyword 누락·빈 값·50자 초과",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<List<ProductSuggestionResponse>> getSuggestions(ProductSuggestionRequest request);

    @Operation(summary = "최근 3일 많이 팔린 상품 순위 (홈 화면)",
            description = "최근 3일 동안 결제 완료된 주문의 판매 수량 순으로 최대 10개를 반환합니다. 로그인 없이 조회할 수 있습니다.\n\n"
                    + "- 취소된 주문과 품절 상품은 제외합니다\n"
                    + "- 순위는 1분마다 다시 계산되며, 그 시각이 updatedAt 입니다. 홈에 들어올 때 한 번만 조회하면 됩니다\n"
                    + "- 홈에는 앞에서 5개만 보여주면 됩니다\n"
                    + "- 판매 내역이 없으면 products 가 빈 배열입니다")
    @ApiResponse(responseCode = "200", description = "성공")
    ResponseEntity<BestSellersResponse> getBestSellers();

    @Operation(summary = "상품 상세 조회",
            description = "원재료·알레르기·영양성분·제조원 등 상품 상세 정보와 소분류/대분류 카테고리를 함께 반환합니다. "
                    + "품절 상품도 조회되며(soldOut=true), 할인 중이면 discountRate·discountedPrice 가 채워집니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "productId 형식 오류",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 상품 (PRODUCT404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<ProductDetailResponse> getProduct(@Parameter(description = "상품 id", example = "20602") Long productId);
}
