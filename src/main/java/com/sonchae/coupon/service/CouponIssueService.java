package com.sonchae.coupon.service;

import com.sonchae.coupon.controller.dto.response.CouponIssueResponse;
import com.sonchae.coupon.service.gate.CouponGate;
import com.sonchae.coupon.service.processor.CouponIssueProcessor;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 쿠폰 발급 진입점. 두 단계로 나뉜다.
 * <ol>
 *   <li>CouponGate (coupon.issue.gate): 기간·중복·수량을 먼저 걸러 당첨자만 통과시킨다</li>
 *   <li>CouponIssueProcessor (coupon.issue.mode): 통과한 요청을 바로 저장(sync)하거나 Kafka 로 보낸다(kafka)</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class CouponIssueService {

    private final CouponGate couponGate;
    private final CouponIssueProcessor couponIssueProcessor;
    private final Clock clock;

    public CouponIssueResponse issue(Long userId, Long couponId) {
        LocalDateTime now = LocalDateTime.now(clock);
        // 관문에서 자리를 잡은 뒤 process 를 실행한다. process 가 실패하면 관문이 자리를 되돌린다
        return couponGate.pass(couponId, userId, now, () -> couponIssueProcessor.process(userId, couponId, now));
    }
}
