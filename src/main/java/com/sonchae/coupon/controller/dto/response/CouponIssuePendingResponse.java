package com.sonchae.coupon.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;

@Schema(description = "쿠폰 발급 신청 접수 (Kafka 모드). 자리는 확보됐고, 저장이 끝나면 내 쿠폰 목록에 나타난다 (보통 1초 이내)")
public record CouponIssuePendingResponse(
        @Schema(description = "쿠폰 id", example = "2") Long couponId,
        @Schema(description = "PENDING: 접수됨, 저장 대기", example = "PENDING") String status,
        @Schema(description = "신청 시각 (KST). 저장되면 이 시각이 받은 시각이 된다", example = "2026-12-08T12:00:01")
        LocalDateTime requestedAt
) implements CouponIssueResponse {

    public static CouponIssuePendingResponse of(Long couponId, LocalDateTime requestedAt) {
        return new CouponIssuePendingResponse(couponId, "PENDING", requestedAt);
    }

    @Override
    public HttpStatus httpStatus() {
        return HttpStatus.ACCEPTED;
    }
}
