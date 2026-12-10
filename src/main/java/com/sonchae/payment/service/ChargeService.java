package com.sonchae.payment.service;

import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.response.ChargeStartResponse;
import com.sonchae.payment.domain.PgTransaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 잔액 충전 조율자. <b>트랜잭션을 걸지 않는다</b> — 경계를 {@link ChargeProcessor} 의
 * 메서드로 나누고 순서대로 호출하며, 외부 호출은 그 사이에서 한다.
 *
 * <p>토스 입장에서 충전과 주문 결제는 완전히 같은 결제다. 그래서 {@code payment/toss} 의
 * 클라이언트를 공유하고, 우리가 결과를 어디에 적는지만 다르다
 * ({@code pg_transaction.purpose} 가 그 구분을 들고 있다).
 *
 * <p><b>여기서 다루는 문제는 경합이 아니라 두 시스템 사이의 간격이다.</b>
 * 토스에 쓰기와 우리 DB 에 쓰기를 한 트랜잭션으로 묶을 수 없으므로 (dual write),
 * "항상 일치" 를 포기하고 "결국 일치" 를 만든다 — 어긋남을 발견하고, 멱등하게 복구하고,
 * 복구를 반드시 돌린다.
 *
 * <p>충전 조율이 {@code payment} 패키지에 있는 이유: 토스 클라이언트를 {@code wallet} 이
 * 의존하면 {@code wallet → payment} 가 생기고, {@code payment → wallet} 이 이미 있어
 * 순환이 된다 (Spring 이 기동을 거부한다).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChargeService {

    private final ChargeProcessor processor;

    /**
     * 충전 시작. 결제창을 띄우기 전에 거래를 DB 에 남긴다.
     *
     * <p>이 단계가 있어야 <b>"토스는 승인했는데 우리는 그 거래를 아예 모른다" 가 불가능</b>해진다.
     * 우리가 {@code orderId} 를 만들어 저장했으므로, 나중에 그 거래를 추적할 근거가 생긴다.
     */
    public ChargeStartResponse start(Long userId, ChargeStartRequest request) {
        PgTransaction transaction = processor.start(userId, request.amount());   // TX1
        return ChargeStartResponse.from(transaction);
    }
}
