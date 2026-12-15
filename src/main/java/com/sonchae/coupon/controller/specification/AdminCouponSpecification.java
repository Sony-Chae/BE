package com.sonchae.coupon.controller.specification;

import com.sonchae.coupon.controller.dto.request.CouponCreateRequest;
import com.sonchae.coupon.controller.dto.response.CouponResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "쿠폰 (관리자)", description = "선착순 쿠폰 생성 API. ROLE_ADMIN 필요")
public interface AdminCouponSpecification {

    @Operation(summary = "선착순 특별 쿠폰 생성",
            description = "opensAt 에 열리고 closesAt 에 마감되며, 그 사이 totalQuantity 장까지 1인 1매로 발급되는 쿠폰을 만듭니다. 시각은 한국 시간(KST).\n\n"
                    + "- opensAt 이 과거면 만들자마자 열립니다 (수동 테스트용)\n"
                    + "- 기간: opensAt < closesAt, closesAt 은 현재 이후\n"
                    + "- 받은 쿠폰의 사용 기한은 받은 시각 + 7일입니다 (회차 마감과 별개)\n"
                    + "- 전체 상품 합계 30,000원 이상 구매 시 5,000원 할인으로 고정이라 입력받지 않습니다\n"
                    + "- 매일 12·14·16·20시 카테고리 쿠폰(그 카테고리 합계 10,000원 이상 구매 시 3,000원 할인)은 스케줄러가 자동으로 만듭니다")
    @ApiResponse(responseCode = "201", description = "생성 성공")
    @ApiResponse(responseCode = "400", description = "요청 값 오류, 기간 오류 (COUPON400-INVALID_PERIOD)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "403", description = "관리자 권한 없음",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CouponResponse> createCoupon(CouponCreateRequest request);
}
