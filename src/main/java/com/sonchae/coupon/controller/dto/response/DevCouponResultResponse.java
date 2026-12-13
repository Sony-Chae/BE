package com.sonchae.coupon.controller.dto.response;

import com.sonchae.coupon.domain.Coupon;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "부하 테스트 결과. 정상이면 수량이 모두 같다 (kafka 모드는 컨슈머가 다 저장한 뒤)")
public record DevCouponResultResponse(
        @Schema(description = "지금 서버에 켜진 발급 방식", example = "RedisCouponGate + ConditionalUpdateCouponIssuer")
        String issuer,
        @Schema(description = "준비한 수량", example = "100") int totalQuantity,
        @Schema(description = "Redis 관문을 통과한 수. 관문이 없거나(gate=none) 아직 적재 전이면 null", example = "100")
        Integer gateIssuedCount,
        @Schema(description = "coupon.issued_quantity 에 기록된 수량", example = "100") int issuedQuantity,
        @Schema(description = "실제로 발급된 건수 (coupon_history 행 수)", example = "100") int historyCount
) {
    public static DevCouponResultResponse of(String issuer, Coupon coupon, Integer gateIssuedCount, int historyCount) {
        return new DevCouponResultResponse(issuer, coupon.getTotalQuantity(), gateIssuedCount,
                coupon.getIssuedQuantity(), historyCount);
    }
}
