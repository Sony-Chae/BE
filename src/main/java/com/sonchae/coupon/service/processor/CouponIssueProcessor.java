package com.sonchae.coupon.service.processor;

import com.sonchae.coupon.controller.dto.response.CouponIssueResponse;
import java.time.LocalDateTime;

/**
 * 관문(CouponGate)을 통과한 발급 요청을 처리한다. coupon.issue.mode 로 구현체를 고른다.
 * <ul>
 *   <li>sync (기본): 요청 안에서 바로 DB 에 저장한다 ({@link SyncCouponIssueProcessor})</li>
 *   <li>kafka: Kafka 로 보내고 바로 응답한다. 저장은 컨슈머가 모아서 한다</li>
 * </ul>
 * 예외를 던지면 관문이 잡아 둔 자리를 되돌린다.
 */
public interface CouponIssueProcessor {

    CouponIssueResponse process(Long userId, Long couponId, LocalDateTime now);
}
