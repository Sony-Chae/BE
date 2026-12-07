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

    @Operation(summary = "선착순 쿠폰 생성",
            description = "opensAt 에 열리고 totalQuantity 장까지 1인 1매로 발급되는 쿠폰을 만듭니다. 시각은 한국 시간(KST).\n\n"
                    + "- opensAt 이 과거면 만들자마자 열립니다 (수동 테스트용)\n"
                    + "- 기간: opensAt < expiresAt, expiresAt 은 현재 이후\n"
                    + "- FIXED(정액): discountValue 는 원 단위 정수, maxDiscountAmount 는 지정할 수 없음\n"
                    + "- PERCENTAGE(정률): discountValue 는 0 초과 100 이하, maxDiscountAmount 로 상한 지정 가능")
    @ApiResponse(responseCode = "201", description = "생성 성공")
    @ApiResponse(responseCode = "400", description = "요청 값 오류, 기간 오류 (COUPON400-INVALID_PERIOD), "
            + "할인 규칙 오류 (COUPON400-INVALID_DISCOUNT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "403", description = "관리자 권한 없음",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CouponResponse> createCoupon(CouponCreateRequest request);
}
