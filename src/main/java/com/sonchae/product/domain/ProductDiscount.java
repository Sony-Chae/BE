package com.sonchae.product.domain;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 상품 할인 (product_discount 1행). 회차마다 통째로 교체된다. started_at 은 DB 기본값으로 채운다. */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ProductDiscount {
    private Long productId;
    private int discountRate;
    private int discountedPrice;

    /** 원가에 할인율(%)을 적용하고 1의 자리에서 반올림한다. 예) 9,800원 13% → 8,526 → 8,530원 */
    public static ProductDiscount create(Long productId, int price, int discountRate) {
        return new ProductDiscount(productId, discountRate, discountedPrice(price, discountRate));
    }

    static int discountedPrice(int price, int discountRate) {
        // price * (100 - rate) 는 "원 × 100" 단위. 1,000 으로 나누며 반올림(+500)하면 10원 단위가 된다. 부동소수점 오차 없음
        long hundredths = (long) price * (100 - discountRate);
        return (int) ((hundredths + 500) / 1000 * 10);
    }
}
