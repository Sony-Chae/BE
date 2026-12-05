package com.sonchae.product.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProductDiscountTest {

    @ParameterizedTest(name = "{0}원 {1}% → {2}원")
    @CsvSource({
            "9800, 13, 8530",   // 8526 → 반올림 8530
            "9800, 10, 8820",   // 나누어떨어짐
            "1250, 20, 1000",
            "4350, 11, 3870",   // 3871.5 → 3870 (1의 자리 1.5 → 내림)
            "1450, 15, 1230",   // 1232.5 → 1230
            "1250, 18, 1030",   // 1025 → 정확히 5 → 올림 1030
            "800, 19, 650",     // 648 → 650
            "100000, 20, 80000",
    })
    void 할인가는_1의_자리에서_반올림한다(int price, int rate, int expected) {
        assertThat(ProductDiscount.discountedPrice(price, rate)).isEqualTo(expected);
    }

    @Test
    void create_는_할인율과_할인가를_담는다() {
        ProductDiscount discount = ProductDiscount.create(1L, 9800, 13);
        assertThat(discount.getProductId()).isEqualTo(1L);
        assertThat(discount.getDiscountRate()).isEqualTo(13);
        assertThat(discount.getDiscountedPrice()).isEqualTo(8530);
    }
}
