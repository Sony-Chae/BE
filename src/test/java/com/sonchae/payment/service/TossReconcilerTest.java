package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.constants.ReconcileOutcome;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossError;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 대사 검증. <b>미정합을 인위적으로 만들고 복구되는지</b>를 본다 —
 * 쿼리만 작성하고 "돌 것이다" 로 끝내지 않는다.
 *
 * <p>배치를 끄고({@code enabled=false}) 복구 로직을 직접 호출한다. 스케줄러가 테스트 중에
 * 끼어들면 결과가 비결정적이 된다.
 *
 * <p>가장 중요한 단정: <b>결과를 모르는 상태에서 점유를 풀지 않는다.</b>
 * 풀면 승인된 주문의 재고가 다른 사람에게 팔린다.
 */
@SpringBootTest
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("대사와 복구")
class TossReconcilerTest {

    private static final int AMOUNT = 10_000;
    private static final int INITIAL_STOCK = 50;

    @Autowired ChargeService chargeService;
    @Autowired PaymentService paymentService;
    @Autowired PaymentProcessor processor;
    @Autowired OrderService orderService;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean TossClient tossClient;

    private Long userId;
    private String paymentKey;

    @BeforeEach
    void setUp() {
        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        paymentKey = "test_key_" + UUID.randomUUID();
    }

    private TossPaymentResponse done(String orderId, int amount) {
        return new TossPaymentResponse(paymentKey, orderId, "DONE", amount, amount, "KRW",
                OffsetDateTime.parse("2026-12-11T21:00:00+09:00"), "카드", null, "{}");
    }

    private TossPaymentResponse status(String orderId, String st, int amount) {
        return new TossPaymentResponse(paymentKey, orderId, st, amount, amount, "KRW",
                null, "카드", new TossError("PAY_PROCESS_ABORTED", "결제가 중단되었습니다."), "{}");
    }

    @Nested
    @DisplayName("충전")
    class Charge {

        private String orderId;
        private int balanceBefore;

        @BeforeEach
        void start() {
            orderId = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();
            balanceBefore = balance();
        }

        /** 승인 요청을 보냈지만 결과를 못 들은 상태 (CONFIRMING + paymentKey 저장) */
        private void givenConfirmTimedOut() {
            given(tossClient.confirm(anyString(), anyString(), anyInt()))
                    .willThrow(new TossApiException(null, null));
            try {
                chargeService.confirm(userId, orderId, new ChargeConfirmRequest(paymentKey, AMOUNT));
            } catch (RuntimeException ignored) {
                // 503 이 정상이다
            }
            assertThat(txStatus(orderId)).isEqualTo("CONFIRMING");
        }

        @Test
        @DisplayName("토스가 DONE 이면 잔액에 반영한다 — 이게 복구다")
        void 승인을_놓친_건() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.of(done(orderId, AMOUNT)));

            ReconcileOutcome outcome = reconcileCharge(orderId);

            assertThat(outcome).isEqualTo(ReconcileOutcome.APPLIED);
            assertThat(txStatus(orderId)).isEqualTo("APPROVED");
            assertThat(balance()).isEqualTo(balanceBefore + AMOUNT);
            assertThat(balance()).isEqualTo(ledgerSum());
        }

        @Test
        @DisplayName("세 번 돌려도 원장은 한 줄 — 멱등해야 복구를 반복할 수 있다")
        void 멱등() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.of(done(orderId, AMOUNT)));

            assertThat(reconcileCharge(orderId)).isEqualTo(ReconcileOutcome.APPLIED);
            assertThat(reconcileCharge(orderId)).isEqualTo(ReconcileOutcome.ALREADY);
            assertThat(reconcileCharge(orderId)).isEqualTo(ReconcileOutcome.ALREADY);

            assertThat(balance()).isEqualTo(balanceBefore + AMOUNT);
            assertThat(balance()).isEqualTo(ledgerSum());
        }

        @Test
        @DisplayName("confirm 을 안 보낸 건은 조회하지 않고 만료 — 물어볼 수단이 없고 승인도 없다")
        void 버려진_시도() {
            ReconcileOutcome outcome = reconcileCharge(orderId);

            assertThat(outcome).isEqualTo(ReconcileOutcome.EXPIRED);
            assertThat(txStatus(orderId)).isEqualTo("EXPIRED");
            assertThat(balance()).isEqualTo(balanceBefore);
            verify(tossClient, never()).findByPaymentKey(anyString());
        }

        @Test
        @DisplayName("토스가 중단으로 답하면 실패로 확정한다")
        void 중단된_결제() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(status(orderId, "ABORTED", AMOUNT)));

            assertThat(reconcileCharge(orderId)).isEqualTo(ReconcileOutcome.FAILED);
            assertThat(txStatus(orderId)).isEqualTo("FAILED");
            assertThat(balance()).isEqualTo(balanceBefore);
        }

        @Test
        @DisplayName("아직 승인 전이면 확정하지 않는다 — 다음 주기에 다시 본다")
        void 승인_대기() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(status(orderId, "IN_PROGRESS", AMOUNT)));

            assertThat(reconcileCharge(orderId)).isEqualTo(ReconcileOutcome.PENDING);
            assertThat(txStatus(orderId)).isEqualTo("CONFIRMING");   // 그대로 남는다
        }

        @Test
        @DisplayName("조회 결과가 우리 거래와 다르면 상태를 바꾸지 않는다 — 사람이 봐야 한다")
        void 불일치() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(done("남의-주문번호", AMOUNT)));

            assertThat(reconcileCharge(orderId)).isEqualTo(ReconcileOutcome.MISMATCH);
            assertThat(txStatus(orderId)).isEqualTo("CONFIRMING");
            assertThat(balance()).isEqualTo(balanceBefore);
        }

        private ReconcileOutcome reconcileCharge(String id) {
            return chargeService.findChargeForReconcile(id).map(chargeService::reconcile).orElseThrow();
        }
    }

    @Nested
    @DisplayName("바로결제 — 점유 해제가 추가된다")
    class PgPayment {

        private Long orderId;
        private Long productId;
        private int amount;

        @BeforeEach
        void start() {
            productId = jdbc.queryForObject(
                    "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id ORDER BY p.id LIMIT 1",
                    Long.class);
            jdbc.update("UPDATE stock SET quantity = ? WHERE product_id = ?", INITIAL_STOCK, productId);
            orderId = orderService.create(userId,
                    new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
            amount = jdbc.queryForObject("SELECT total_amount FROM orders WHERE id = ?",
                    Integer.class, orderId);
            paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));
            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);   // 점유됐다
        }

        private void givenConfirmTimedOut() {
            given(tossClient.confirm(anyString(), anyString(), anyInt()))
                    .willThrow(new TossApiException(null, null));
            try {
                paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, amount));
            } catch (RuntimeException ignored) {
                // 503 이 정상이다
            }
        }

        @Test
        @DisplayName("토스가 DONE 이면 주문을 확정하고 점유를 판매로 남긴다")
        void 승인을_놓친_건() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(done(pgOrderId(), amount)));

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.APPLIED);
            assertThat(orderStatus()).isEqualTo("PAID");
            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);   // 그대로. 팔렸다
            assertThat(releasedCount()).isZero();
        }

        @Test
        @DisplayName("confirm 을 안 보낸 건은 만료하고 점유를 풀어준다")
        void 버려진_시도() {
            // confirm 을 호출하지 않았다 → pg_payment_key 가 없다
            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.EXPIRED);

            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);   // 풀렸다
            assertThat(releasedCount()).isEqualTo(1);
            assertThat(historyNetDelta()).isZero();                 // 점유 -1 + 해제 +1
            assertThat(orderStatus()).isEqualTo("PENDING");
        }

        @Test
        @DisplayName("토스가 중단으로 답하면 실패 확정 + 점유 해제")
        void 중단된_결제() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(status(pgOrderId(), "ABORTED", amount)));

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.FAILED);
            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
            assertThat(historyNetDelta()).isZero();
        }

        @Test
        @DisplayName("아직 승인 전이면 점유를 유지한다 — 풀면 승인된 주문의 재고가 남에게 팔린다")
        void 승인_대기에는_점유_유지() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(status(pgOrderId(), "IN_PROGRESS", amount)));

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.PENDING);

            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);   // 유지
            assertThat(releasedCount()).isZero();
        }

        @Test
        @DisplayName("조회 불일치에도 점유를 풀지 않는다")
        void 불일치에는_점유_유지() {
            givenConfirmTimedOut();
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(done("남의-주문번호", amount)));

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.MISMATCH);

            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
            assertThat(releasedCount()).isZero();
        }

        @Test
        @DisplayName("세 번 돌려도 재고가 한 번만 풀린다")
        void 멱등() {
            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.EXPIRED);
            reconcilePg();
            reconcilePg();

            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
            assertThat(releasedCount()).isEqualTo(1);
            assertThat(historyNetDelta()).isZero();
        }

        @Test
        @DisplayName("close 를 직접 두 번 불러도 재고는 한 번만 풀린다 — 상태 전이의 적용 행 수가 막는다")
        void close_가_멱등하다() {
            // reconcilePg 의 isClosed 가드를 건너뛰고 아래 층만 검증한다.
            // 두 겹 중 어느 쪽이 일하는지 결과만 보면 구분할 수 없다
            var row = paymentService.findPgPaymentForReconcile(pgTransactionId()).orElseThrow();

            assertThat(processor.terminatePgPayment(row, null, true)).isTrue();
            assertThat(processor.terminatePgPayment(row, null, true)).isFalse();
            assertThat(processor.terminatePgPayment(row, null, true)).isFalse();

            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
            assertThat(releasedCount()).isEqualTo(1);
        }

        private Long pgTransactionId() {
            return jdbc.queryForObject("""
                    SELECT t.id FROM pg_transaction t
                      JOIN order_payment p ON p.pg_transaction_id = t.id
                     WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", Long.class, orderId);
        }

        private ReconcileOutcome reconcilePg() {
            return paymentService.findPgPaymentForReconcile(pgTransactionId())
                    .map(paymentService::reconcilePg).orElseThrow();
        }

        private String pgOrderId() {
            return jdbc.queryForObject("""
                    SELECT t.pg_order_id FROM pg_transaction t
                      JOIN order_payment p ON p.pg_transaction_id = t.id
                     WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
        }

        private int stockQuantity() {
            return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?",
                    Integer.class, productId);
        }

        private int releasedCount() {
            return jdbc.queryForObject(
                    "SELECT COUNT(*) FROM stock_history WHERE ref_id = ? AND reason = 'ORDER_RELEASED'",
                    Integer.class, orderId);
        }

        private int historyNetDelta() {
            return jdbc.queryForObject("SELECT COALESCE(SUM(delta),0) FROM stock_history WHERE ref_id = ?",
                    Integer.class, orderId);
        }

        private String orderStatus() {
            return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
        }
    }

    // ---------- 공용 도우미 ----------

    private int balance() {
        Integer b = jdbc.queryForObject(
                "SELECT COALESCE((SELECT balance FROM wallet WHERE user_id = ?), 0)", Integer.class, userId);
        return b == null ? 0 : b;
    }

    private int ledgerSum() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM wallet_ledger WHERE user_id = ?",
                Integer.class, userId);
    }

    private String txStatus(String pgOrderId) {
        return jdbc.queryForObject("SELECT status FROM pg_transaction WHERE pg_order_id = ?",
                String.class, pgOrderId);
    }

    @Nested
    @DisplayName("취소 — 방향이 반대다. 돈이 나갔는지를 본다")
    class PgCancel {

        private Long orderId;
        private Long productId;
        private int amount;

        /** 승인까지 끝낸 뒤 취소 처리권만 잡은 상태 — 외부 응답을 못 들은 거래다 */
        @BeforeEach
        void approveAndClaimCancel() {
            productId = jdbc.queryForObject(
                    "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id ORDER BY p.id LIMIT 1",
                    Long.class);
            jdbc.update("UPDATE stock SET quantity = ? WHERE product_id = ?", INITIAL_STOCK, productId);
            orderId = orderService.create(userId,
                    new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
            amount = jdbc.queryForObject("SELECT total_amount FROM orders WHERE id = ?",
                    Integer.class, orderId);
            paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));
            given(tossClient.confirm(anyString(), anyString(), anyInt()))
                    .willReturn(done(pgOrderId(), amount));
            paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, amount));

            var row = paymentService.findPgPaymentForReconcile(pgTransactionId()).orElseThrow();
            assertThat(processor.claimCanceling(row)).isTrue();
            assertThat(pgStatus()).isEqualTo("CANCELING");
        }

        @Test
        @DisplayName("토스가 CANCELED 면 취소를 마무리한다 — 주문 취소 + 재고 복구")
        void 취소를_놓친_건() {
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(canceled(pgOrderId())));

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.APPLIED);
            assertThat(pgStatus()).isEqualTo("CANCELED");
            assertThat(orderStatus()).isEqualTo("CANCELED");
            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
            assertThat(canceledCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("토스가 아직 DONE 이면 승인으로 되돌린다 — 취소가 반영되지 않은 것이 확정이다")
        void 취소가_반영되지_않은_건() {
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(done(pgOrderId(), amount)));

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.FAILED);
            assertThat(pgStatus()).isEqualTo("APPROVED");       // CANCELING 에 갇히지 않는다
            assertThat(orderStatus()).isEqualTo("PAID");
            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
            assertThat(canceledCount()).isZero();
        }

        @Test
        @DisplayName("세 번 돌려도 재고가 한 번만 복구된다")
        void 멱등() {
            given(tossClient.findByPaymentKey(paymentKey))
                    .willReturn(Optional.of(canceled(pgOrderId())));

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.APPLIED);
            reconcilePg();
            reconcilePg();

            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
            assertThat(canceledCount()).isEqualTo(1);
            assertThat(historyNetDelta()).isZero();             // 점유 -1 + 복구 +1
        }

        @Test
        @DisplayName("토스가 모르는 결제면 손대지 않는다 — 되돌리지도 확정하지도 않는다")
        void 조회_불가는_보류() {
            given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.empty());

            assertThat(reconcilePg()).isEqualTo(ReconcileOutcome.MISMATCH);
            assertThat(pgStatus()).isEqualTo("CANCELING");
            assertThat(orderStatus()).isEqualTo("PAID");
            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
        }

        @Test
        @DisplayName("applyPgCancel 을 직접 두 번 불러도 재고는 한 번만 복구된다 — 적용 행 수가 막는다")
        void 확정이_멱등하다() {
            // reconcilePg 의 상태 가드를 건너뛰고 아래 층만 검증한다.
            // 위에서 걸러지면 아래 가드가 일하는지 결과만 보고는 알 수 없다
            var row = paymentService.findPgPaymentForReconcile(pgTransactionId()).orElseThrow();

            assertThat(processor.applyPgCancel(row, "CANCELED")).isTrue();
            assertThat(processor.applyPgCancel(row, "CANCELED")).isFalse();
            assertThat(processor.applyPgCancel(row, "CANCELED")).isFalse();

            assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
            assertThat(canceledCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("확정된 취소는 승인으로 되돌아가지 않는다 — 늦게 도착한 거절 응답을 막는다")
        void 확정_후에는_원복되지_않는다() {
            var row = paymentService.findPgPaymentForReconcile(pgTransactionId()).orElseThrow();
            assertThat(processor.applyPgCancel(row, "CANCELED")).isTrue();   // 대사가 먼저 확정했다

            // 그 뒤에 사용자 요청이 토스에서 403 을 받고 돌아왔다
            assertThat(processor.abandonCancel(row, null)).isFalse();

            assertThat(pgStatus()).isEqualTo("CANCELED");
            assertThat(orderStatus()).isEqualTo("CANCELED");
        }

        private TossPaymentResponse canceled(String pgOrderId) {
            return new TossPaymentResponse(paymentKey, pgOrderId, "CANCELED", amount, 0, "KRW",
                    OffsetDateTime.parse("2026-12-11T21:00:00+09:00"), "카드", null, "{}");
        }

        private ReconcileOutcome reconcilePg() {
            return paymentService.findPgPaymentForReconcile(pgTransactionId())
                    .map(paymentService::reconcilePg).orElseThrow();
        }

        private Long pgTransactionId() {
            return jdbc.queryForObject("""
                    SELECT t.id FROM pg_transaction t
                      JOIN order_payment p ON p.pg_transaction_id = t.id
                     WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", Long.class, orderId);
        }

        private String pgOrderId() {
            return jdbc.queryForObject("""
                    SELECT t.pg_order_id FROM pg_transaction t
                      JOIN order_payment p ON p.pg_transaction_id = t.id
                     WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
        }

        private String pgStatus() {
            return jdbc.queryForObject("""
                    SELECT t.status FROM pg_transaction t
                      JOIN order_payment p ON p.pg_transaction_id = t.id
                     WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
        }

        private String orderStatus() {
            return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
        }

        private int stockQuantity() {
            return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?",
                    Integer.class, productId);
        }

        private int canceledCount() {
            return jdbc.queryForObject(
                    "SELECT COUNT(*) FROM stock_history WHERE ref_id = ? AND reason = 'ORDER_CANCELED'",
                    Integer.class, orderId);
        }

        private int historyNetDelta() {
            return jdbc.queryForObject("SELECT COALESCE(SUM(delta),0) FROM stock_history WHERE ref_id = ?",
                    Integer.class, orderId);
        }
    }
}
