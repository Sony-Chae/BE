package com.sonchae.coupon.service.gate;

import java.time.LocalDateTime;
import java.util.function.Supplier;

/** 쿠폰 발급 요청을 DB 앞에서 거르는 관문. 통과한 요청만 DB 발급을 실행한다. */
public interface CouponGate {

    /** @param issueInDb DB 발급. 실패하면 관문에서 잡아둔 자리를 되돌린다 */
    <T> T pass(Long couponId, Long userId, LocalDateTime now, Supplier<T> issueInDb);
}
