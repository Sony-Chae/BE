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
 * 선착순 쿠폰 (coupon 1행). opens_at 에 열리고 closes_at 에 마감되며, 그 사이 total_quantity 장까지 1인 1매로 발급된다.
 * 받은 쿠폰의 사용 기한은 쿠폰이 아니라 발급분(CouponHistory.expiresAt)이 가진다.
 * 시각은 모두 KST. 상태는 저장하지 않고 status(now) 로 계산한다.
 *
 * 할인은 두 종류다 (최소 주문 금액 조건은 없음).
 *   - 특별 쿠폰 (create)        : 관리자가 만든다. 전체 상품 30%, 상한 없음
 *   - 매일 회차 쿠폰 (createDaily): 스케줄러가 만든다. 대분류 하나에만 15%, 최대 5,000원
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Coupon {

    private static final BigDecimal SPECIAL_DISCOUNT_RATE = BigDecimal.valueOf(30);
    private static final BigDecimal DAILY_DISCOUNT_RATE = BigDecimal.valueOf(15);
    private static final long DAILY_MAX_DISCOUNT_AMOUNT = 5_000L;

    private Long id;
    private String name;
    /** 적용 대상 대분류. null 이면 전체 상품 */
    private Long categoryId;
    private Integer totalQuantity;
    private Integer issuedQuantity;
    private LocalDateTime opensAt;
    private LocalDateTime closesAt;
    private DiscountType discountType;
    private BigDecimal discountValue;
    /** 최대 할인 금액 (원). null 이면 상한 없음 */
    private Long maxDiscountAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 관리자가 전체 상품 30% 특별 쿠폰을 만든다. 기간이 틀리면 400.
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
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(SPECIAL_DISCOUNT_RATE)
                .build();
    }

    /**
     * 스케줄러가 매일 회차 쿠폰을 만든다: 대분류 하나에만 15%, 최대 5,000원.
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
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(DAILY_DISCOUNT_RATE)
                .maxDiscountAmount(DAILY_MAX_DISCOUNT_AMOUNT)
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
