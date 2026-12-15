package com.sonchae.coupon.controller.specification;

import com.sonchae.coupon.controller.dto.response.CouponResponse;
import com.sonchae.coupon.controller.dto.response.DevCouponResultResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "부하 테스트 (loadtest 프로필 전용)")
public interface DevCouponSpecification {

    @Operation(summary = "테스트 쿠폰 생성", description = "바로 열리고 1시간 뒤 발급 마감되는 쿠폰을 만듭니다. k6 의 setup() 에서 호출합니다.")
    @ApiResponse(responseCode = "201", description = "생성 성공")
    ResponseEntity<CouponResponse> createCoupon(@Parameter(description = "발급 수량", example = "100") int totalQuantity);

    @Operation(summary = "발급 결과 확인", description = "준비 수량·기록된 수량·실제 발급 건수를 비교합니다. 셋이 다르면 동시성 문제입니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "404", description = "존재하지 않는 쿠폰 (COUPON404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<DevCouponResultResponse> getResult(@Parameter(description = "쿠폰 id", example = "2") Long couponId);
}
