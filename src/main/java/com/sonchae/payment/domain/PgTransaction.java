package com.sonchae.payment.domain;

import com.sonchae.payment.constants.PgProvider;
import com.sonchae.payment.constants.PgPurpose;
import com.sonchae.payment.constants.PgStatus;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 외부 PG 거래. 충전과 주문 결제가 공유한다 ({@code purpose} 로 구분).
 *
 * <p><b>결제창을 띄우기 전에 먼저 적는다.</b> 그래야 "토스는 승인했는데 우리는 그 거래를
 * 아예 모른다" 가 불가능해진다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PgTransaction {

    private Long id;
    private PgProvider pgProvider;
    private PgPurpose purpose;
    private String pgOrderId;
    private String pgPaymentKey;
    private int amount;
    private PgStatus status;

    /**
     * 충전 거래 시작.
     *
     * <p>{@code pgOrderId} 를 <b>우리가 UUID v4 로 만든다.</b> 세 가지를 동시에 한다.
     * <pre>
     * 토스 제약        6~64자 · 영문/숫자/-_= → UUID 36자가 들어맞는다
     * 멱등키           Idempotency-Key 로 그대로 쓴다 (최대 300자, UUID v4 권장)
     *                 저장돼 있으므로 재시도할 때 같은 키를 다시 만들 수 있다
     * 예측 불가        순번이면 남의 거래 번호를 추측할 수 있다
     * </pre>
     *
     * DB 가 아니라 자바에서 만드는 이유는 insert 전에 값을 알아야 응답에 담을 수 있어서다.
     */
    public static PgTransaction startWalletCharge(int amount) {
        return PgTransaction.builder()
                .pgProvider(PgProvider.TOSS)
                .purpose(PgPurpose.WALLET_CHARGE)
                .pgOrderId(UUID.randomUUID().toString())
                .amount(amount)
                .status(PgStatus.REQUESTED)
                .build();
    }

    /**
     * 주문 결제 거래 시작. 충전과 {@code purpose} 만 다르다 —
     * 토스 입장에서 둘은 완전히 같은 결제이고, 우리가 결과를 어디에 적는지만 갈린다.
     */
    public static PgTransaction startOrderPayment(int amount) {
        return PgTransaction.builder()
                .pgProvider(PgProvider.TOSS)
                .purpose(PgPurpose.ORDER_PAYMENT)
                .pgOrderId(UUID.randomUUID().toString())
                .amount(amount)
                .status(PgStatus.REQUESTED)
                .build();
    }
}
