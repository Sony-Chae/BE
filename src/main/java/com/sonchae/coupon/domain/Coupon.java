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
 * 할인은 모든 쿠폰이 30% 로 같다 (최소 주문 금액·최대 할인 금액 조건 없음).
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Coupon {

    private static final BigDecimal DISCOUNT_RATE = BigDecimal.valueOf(30);

    private Long id;
    private String name;
    private Integer totalQuantity;
    private Integer issuedQuantity;
    private LocalDateTime opensAt;
    private LocalDateTime expiresAt;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 관리자가 새 선착순 30% 할인 쿠폰을 만든다. 기간이 틀리면 400.
     *
     * @param now 현재 시각 (KST). 이미 만료된 쿠폰은 만들 수 없다
     */
    public static Coupon create(String name, int totalQuantity, LocalDateTime opensAt, LocalDateTime expiresAt,
                                LocalDateTime now) {
        validatePeriod(opensAt, expiresAt, now);
        return Coupon.builder()
                .name(name)
                .totalQuantity(totalQuantity)
                .issuedQuantity(0)
                .opensAt(opensAt)
                .expiresAt(expiresAt)
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(DISCOUNT_RATE)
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

    /** 발급 기간이 아니면 409. 수량은 동시 요청끼리 경합하므로 CouponIssuer 가 확인한다. */
    public void validateIssuePeriod(LocalDateTime now) {
        if (now.isBefore(opensAt))
            throw new GeneralException(CouponErrorCode._COUPON_NOT_OPEN);

        if (isExpired(now))
            throw new GeneralException(CouponErrorCode._COUPON_EXPIRED);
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
}
