package com.sonchae.coupon.service.gate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class RedisCouponGateTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 12, 0);

    private final CouponGateStore store = mock(CouponGateStore.class);
    private final RedisCouponGate gate = new RedisCouponGate(store, mock(CouponMapper.class));

    @Test
    void 매진이면_DB_발급을_실행하지_않는다() {
        given(store.enter(1L, 2L, NOW)).willReturn(CouponGateResult.SOLD_OUT);
        @SuppressWarnings("unchecked") Supplier<String> issueInDb = mock(Supplier.class);

        assertThatThrownBy(() -> gate.pass(1L, 2L, NOW, issueInDb))
                .extracting("code").isEqualTo(CouponErrorCode._COUPON_SOLD_OUT);
        verify(issueInDb, never()).get();
    }

    @Test
    void 통과하면_DB_발급_결과를_돌려준다() {
        given(store.enter(1L, 2L, NOW)).willReturn(CouponGateResult.ENTERED);

        assertThat(gate.pass(1L, 2L, NOW, () -> "발급")).isEqualTo("발급");
        verify(store, never()).leave(any(), any());
    }

    @Test
    void DB_장애로_실패하면_자리를_돌려준다() {
        passAndFail(new IllegalStateException("DB 장애"));

        verify(store).leave(1L, 2L);
        verify(store, never()).evict(any());
    }

    @Test
    void DB_가_매진이라면_Redis_를_비워_다시_채우게_한다() {
        passAndFail(new GeneralException(CouponErrorCode._COUPON_SOLD_OUT));

        verify(store).evict(1L);
        verify(store, never()).leave(any(), any());
    }

    @Test
    void DB_에_이미_받은_기록이_있으면_자리를_유지한다() {
        passAndFail(new GeneralException(CouponErrorCode._COUPON_ALREADY_ISSUED));

        verify(store, never()).leave(any(), any());
        verify(store, never()).evict(any());
    }

    private void passAndFail(RuntimeException failure) {
        given(store.enter(1L, 2L, NOW)).willReturn(CouponGateResult.ENTERED);
        assertThatThrownBy(() -> gate.pass(1L, 2L, NOW, () -> { throw failure; })).isSameAs(failure);
    }
}
