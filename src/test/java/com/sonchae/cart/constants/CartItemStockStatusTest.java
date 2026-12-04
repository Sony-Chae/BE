package com.sonchae.cart.constants;

import static com.sonchae.cart.constants.CartItemStockStatus.INSUFFICIENT;
import static com.sonchae.cart.constants.CartItemStockStatus.LOW_STOCK;
import static com.sonchae.cart.constants.CartItemStockStatus.SOLD_OUT;
import static com.sonchae.cart.constants.CartItemStockStatus.SUFFICIENT;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CartItemStockStatusTest {

    @Test
    void 재고가_0이면_담은_수량과_무관하게_품절() {
        assertThat(CartItemStockStatus.of(0, 1)).isEqualTo(SOLD_OUT);
        assertThat(CartItemStockStatus.of(0, 100)).isEqualTo(SOLD_OUT);
    }

    @Test
    void 재고가_담은_수량보다_적으면_부족() {
        assertThat(CartItemStockStatus.of(3, 5)).isEqualTo(INSUFFICIENT);
        assertThat(CartItemStockStatus.of(1, 2)).isEqualTo(INSUFFICIENT);
    }

    @Test
    void 담은_수량은_살_수_있고_재고가_임계값_미만이면_임박() {
        assertThat(CartItemStockStatus.of(1, 1)).isEqualTo(LOW_STOCK);
        assertThat(CartItemStockStatus.of(9, 2)).isEqualTo(LOW_STOCK);
    }

    @Test
    void 재고가_임계값_이상이면_넉넉함() {
        assertThat(CartItemStockStatus.of(10, 2)).isEqualTo(SUFFICIENT);
        assertThat(CartItemStockStatus.of(228, 4)).isEqualTo(SUFFICIENT);
    }

    @Test
    void 임계값_경계는_9와_10에서_갈린다() {
        assertThat(CartItemStockStatus.of(9, 1)).isEqualTo(LOW_STOCK);
        assertThat(CartItemStockStatus.of(10, 1)).isEqualTo(SUFFICIENT);
    }

    @Test
    void 재고가_담은_수량과_같으면_부족이_아니다() {
        assertThat(CartItemStockStatus.of(5, 5)).isEqualTo(LOW_STOCK);
        assertThat(CartItemStockStatus.of(20, 20)).isEqualTo(SUFFICIENT);
    }

    @Test
    void 주문_가능한_상태는_임박과_넉넉함뿐() {
        assertThat(SOLD_OUT.purchasable()).isFalse();
        assertThat(INSUFFICIENT.purchasable()).isFalse();
        assertThat(LOW_STOCK.purchasable()).isTrue();
        assertThat(SUFFICIENT.purchasable()).isTrue();
    }
}
