package com.sonchae.coupon.domain;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 선착순 쿠폰 (coupon 1행). opens_at 에 열리고 closes_at 에 마감되며, 그 사이 total_quantity 장까지 1인 1매로 발급된다.
 * 받은 쿠폰의 사용 기한은 쿠폰이 아니라 발급분(CouponHistory.expiresAt)이 가진다.
 * 시각은 모두 KST. 상태는 저장하지 않고 status(now) 로 계산한다.
 *
 * 할인은 모두 정액이고, 대상 상품의 합계가 최소 금액 이상일 때 쓸 수 있다.
 *   - 특별 쿠폰 (create)        : 관리자가 만든다. 전체 상품 합계 30,000원 이상이면 5,000원 할인
 *   - 매일 회차 쿠폰 (createDaily): 스케줄러가 만든다. 대분류 하나의 합계 10,000원 이상이면 3,000원 할인
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Coupon {

    private static final int SPECIAL_DISCOUNT_AMOUNT = 5_000;
    private static final int SPECIAL_MIN_ORDER_AMOUNT = 30_000;
    private static final int DAILY_DISCOUNT_AMOUNT = 3_000;
    private static final int DAILY_MIN_ORDER_AMOUNT = 10_000;

    private Long id;
    private String name;
    /** 적용 대상 대분류. null 이면 전체 상품 */
    private Long categoryId;
    private Integer totalQuantity;
    private Integer issuedQuantity;
    private LocalDateTime opensAt;
    private LocalDateTime closesAt;
    private DiscountType discountType;
    /** 할인 금액 (원) */
    private Integer discountValue;
    /** 대상 상품 합계가 이 금액 이상이어야 쓸 수 있다 (원) */
    private Integer minOrderAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 관리자가 특별 쿠폰(전체 상품 3만원 이상 5천원 할인)을 만든다. 기간이 틀리면 400.
     *
     * @param now 현재 시각 (KST). 이미 마감된 쿠폰은 만들 수 없다
     */
    public static Coupon create(String name, int totalQuantity, LocalDateTime opensAt, LocalDateTime closesAt,
                                LocalDateTime now) {
        validatePeriod(opensAt, closesAt, now);
        return Coupon.builder()
                .name(name)
                .totalQuantity(totalQuantity)
                .issuedQuantity(0)
                .opensAt(opensAt)
                .closesAt(closesAt)
                .discountType(DiscountType.FIXED)
                .discountValue(SPECIAL_DISCOUNT_AMOUNT)
                .minOrderAmount(SPECIAL_MIN_ORDER_AMOUNT)
                .build();
    }

    /**
     * 스케줄러가 매일 회차 쿠폰(대분류 하나 1만원 이상 3천원 할인)을 만든다.
     *
     * @param categoryId 적용 대상 대분류
     * @param now        현재 시각 (KST). 이미 마감된 회차는 만들 수 없다
     */
    public static Coupon createDaily(String name, Long categoryId, int totalQuantity,
                                     LocalDateTime opensAt, LocalDateTime closesAt, LocalDateTime now) {
        validatePeriod(opensAt, closesAt, now);
        return Coupon.builder()
                .name(name)
                .categoryId(categoryId)
                .totalQuantity(totalQuantity)
                .issuedQuantity(0)
                .opensAt(opensAt)
                .closesAt(closesAt)
                .discountType(DiscountType.FIXED)
                .discountValue(DAILY_DISCOUNT_AMOUNT)
                .minOrderAmount(DAILY_MIN_ORDER_AMOUNT)
                .build();
    }

    public CouponStatus status(LocalDateTime now) {
        if (isClosed(now)) return CouponStatus.CLOSED;
        if (now.isBefore(opensAt)) return CouponStatus.SCHEDULED;
        if (isSoldOut()) return CouponStatus.SOLD_OUT;
        return CouponStatus.OPEN;
    }

    public boolean isClosed(LocalDateTime now) {
        return closesAt != null && !now.isBefore(closesAt);
    }

    /** 발급 기간이 아니면 409. 수량은 동시 요청끼리 경합하므로 CouponIssuer 가 확인한다. */
    public void validateIssuePeriod(LocalDateTime now) {
        if (now.isBefore(opensAt))
            throw new GeneralException(CouponErrorCode._COUPON_NOT_OPEN);

        if (isClosed(now))
            throw new GeneralException(CouponErrorCode._COUPON_CLOSED);
    }

    public boolean isSoldOut() {
        return issuedQuantity >= totalQuantity;
    }

    public int remainingQuantity() {
        return Math.max(totalQuantity - issuedQuantity, 0);
    }

    private static void validatePeriod(LocalDateTime opensAt, LocalDateTime closesAt, LocalDateTime now) {
        // 오픈 시각이 과거여도 허용한다 — 만들자마자 열리는 쿠폰 (Swagger 수동 테스트에 쓴다)
        if (!opensAt.isBefore(closesAt) || !now.isBefore(closesAt)) {
            throw new GeneralException(CouponErrorCode._COUPON_INVALID_PERIOD);
        }
    }
}
