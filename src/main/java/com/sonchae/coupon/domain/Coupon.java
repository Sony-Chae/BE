package com.sonchae.coupon.domain;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 선착순 쿠폰 (coupon 1행). opens_at 에 열리고 total_quantity 장까지 1인 1매로 발급된다.
 * 시각은 모두 KST. 상태는 저장하지 않고 status(now) 로 계산한다.
 *
 * 할인 규칙은 V11 의 CHECK 제약과 같은 조건을 create 에서 먼저 검증한다 (DB 는 최후 방어선).
 * discountType 이 NULL 인 행은 V1 시드 쿠폰(할인 규칙 도입 전)뿐이다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Coupon {

    private static final BigDecimal MAX_PERCENTAGE = BigDecimal.valueOf(100);

    private Long id;
    private String name;
    private Integer totalQuantity;
    private Integer issuedQuantity;
    private LocalDateTime opensAt;
    private LocalDateTime expiresAt;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private Long minOrderAmount;
    private Long maxDiscountAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 관리자가 새 선착순 쿠폰을 만든다. 기간·할인 규칙이 틀리면 400.
     *
     * @param now 현재 시각 (KST). 이미 만료된 쿠폰은 만들 수 없다
     */
    public static Coupon create(String name, int totalQuantity, LocalDateTime opensAt, LocalDateTime expiresAt,
                                DiscountType discountType, BigDecimal discountValue,
                                Long minOrderAmount, Long maxDiscountAmount, LocalDateTime now) {
        validatePeriod(opensAt, expiresAt, now);
        validateDiscount(discountType, discountValue, maxDiscountAmount);
        return Coupon.builder()
                .name(name)
                .totalQuantity(totalQuantity)
                .issuedQuantity(0)
                .opensAt(opensAt)
                .expiresAt(expiresAt)
                .discountType(discountType)
                .discountValue(discountValue)
                .minOrderAmount(minOrderAmount)
                .maxDiscountAmount(maxDiscountAmount)
                .build();
    }

    public CouponStatus status(LocalDateTime now) {
        if (isExpired(now)) return CouponStatus.EXPIRED;
        if (now.isBefore(opensAt)) return CouponStatus.SCHEDULED;
        if (isSoldOut()) return CouponStatus.SOLD_OUT;
        return CouponStatus.OPEN;
    }

    public boolean isExpired(LocalDateTime now) {
        return expiresAt != null && !now.isBefore(expiresAt);
    }

    public boolean isSoldOut() {
        return issuedQuantity >= totalQuantity;
    }

    public int remainingQuantity() {
        return Math.max(totalQuantity - issuedQuantity, 0);
    }

    private static void validatePeriod(LocalDateTime opensAt, LocalDateTime expiresAt, LocalDateTime now) {
        // 오픈 시각이 과거여도 허용한다 — 만들자마자 열리는 쿠폰 (Swagger 수동 테스트에 쓴다)
        if (!opensAt.isBefore(expiresAt) || !now.isBefore(expiresAt)) {
            throw new GeneralException(CouponErrorCode._COUPON_INVALID_PERIOD);
        }
    }

    private static void validateDiscount(DiscountType type, BigDecimal value, Long maxDiscountAmount) {
        boolean valid = switch (type) {
            // 정액은 원 단위 정수, 상한 개념이 없다
            case FIXED -> value.stripTrailingZeros().scale() <= 0 && maxDiscountAmount == null;
            case PERCENTAGE -> value.compareTo(MAX_PERCENTAGE) <= 0;
        };
        if (!valid) {
            throw new GeneralException(CouponErrorCode._COUPON_INVALID_DISCOUNT);
        }
    }
}
