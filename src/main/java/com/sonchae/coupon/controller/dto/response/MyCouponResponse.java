package com.sonchae.coupon.controller.dto.response;

import com.sonchae.coupon.constants.MyCouponStatus;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.mapper.dto.MyCouponRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;

@Schema(description = "내가 받은 쿠폰. 시각은 모두 한국 시간(KST)")
public record MyCouponResponse(
        @Schema(description = "발급 id. 주문에 쿠폰을 적용할 때 쓴다", example = "15") Long couponHistoryId,
        @Schema(description = "쿠폰 id", example = "2") Long couponId,
        @Schema(description = "쿠폰 이름", example = "12시 과자·간식 할인 쿠폰") String name,
        @Schema(description = "적용 대상 대분류 id. null 이면 전체 상품", example = "1") Long categoryId,
        @Schema(description = "할인율 (%)", example = "15") int discountRate,
        @Schema(description = "최대 할인 금액 (원). null 이면 상한 없음", example = "5000") Long maxDiscountAmount,
        @Schema(description = "상태. AVAILABLE(사용 가능) | USED(사용됨) | EXPIRED(사용 기한 지남)", example = "AVAILABLE")
        MyCouponStatus status,
        @Schema(description = "받은 시각", example = "2026-12-08T12:00:01") LocalDateTime issuedAt,
        @Schema(description = "사용 기한. 받은 시각 + 7일", example = "2026-12-15T12:00:01") LocalDateTime expiresAt
) implements CouponIssueResponse {

    /** 쿠폰 받기(sync)로 방금 저장됐을 때 */
    @Override
    public HttpStatus httpStatus() {
        return HttpStatus.CREATED;
    }

    /** 방금 받은 쿠폰: 아직 안 썼고 기한이 7일 남았으니 항상 AVAILABLE */
    public static MyCouponResponse of(Coupon coupon, CouponHistory history) {
        return new MyCouponResponse(history.getId(), coupon.getId(), coupon.getName(), coupon.getCategoryId(),
                coupon.getDiscountValue().intValue(), coupon.getMaxDiscountAmount(), MyCouponStatus.AVAILABLE,
                history.getIssuedAt(), history.getExpiresAt());
    }

    public static MyCouponResponse of(MyCouponRow row, LocalDateTime now) {
        return new MyCouponResponse(row.couponHistoryId(), row.couponId(), row.name(), row.categoryId(),
                row.discountValue().intValue(), row.maxDiscountAmount(), MyCouponStatus.of(row.used(), row.expiresAt(), now),
                row.issuedAt(), row.expiresAt());
    }
}
