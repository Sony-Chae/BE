package com.sonchae.coupon.controller.specification;

import com.sonchae.coupon.controller.dto.request.CouponIssueRequest;
import com.sonchae.coupon.controller.dto.response.MyCouponResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "내 쿠폰", description = "선착순 쿠폰 받기 API")
public interface MyCouponSpecification {

    @Operation(summary = "쿠폰 받기 (선착순)", description = "오픈된 쿠폰을 선착순으로 1인 1매 받습니다.")
    @ApiResponse(responseCode = "201", description = "발급 성공")
    @ApiResponse(responseCode = "400", description = "요청 값 오류",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 쿠폰 (COUPON404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "오픈 전 (COUPON409-NOT_OPEN), 만료 (COUPON409-EXPIRED), "
            + "소진 (COUPON409-SOLD_OUT), 이미 받음 (COUPON409-ALREADY_ISSUED)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<MyCouponResponse> issueCoupon(@Parameter(hidden = true) Long userId, CouponIssueRequest request);
}
