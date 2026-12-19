package com.sonchae.payment.toss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

/**
 * 외부 호출 없이 검증되는 부분. <b>네트워크도 키도 필요 없다</b> — CI 에서 돈다.
 *
 * <p>검증 대상을 쪼갠 이유: 이전에 "토스 연동 검증" 하나로 묶었다가,
 * 엔드포인트 권한 실패가 정상 응답과 같은 값({@code Optional.empty})으로 나와서 놓쳤다.
 * 테스트 하나가 검증 대상 하나를 보고, 그 단정이 참이 되는 경로가 하나여야 한다.
 *
 * <p>{@code ObjectMapper} 를 직접 만들지 않고 주입받는다 —
 * 운영이 쓰는 설정과 다른 매퍼로 매핑을 검증하면 의미가 없다.
 */
@SpringBootTest
@DisplayName("토스 클라이언트 (외부 호출 없음)")
class TossClientTest {

    @Autowired ObjectMapper objectMapper;

    private TossClient clientWith(String secretKey) {
        return new TossClient(new TossProperties(secretKey), objectMapper);
    }

    @Nested
    @DisplayName("인증 헤더")
    class Authorization {

        @Test
        @DisplayName("시크릿 키 뒤에 콜론을 붙여 base64 한다 — 콜론을 빼면 토스가 401 을 준다")
        void 콜론을_포함한다() {
            // base64("test_abc:") == "dGVzdF9hYmM6"  (콜론 없으면 "dGVzdF9hYmM=")
            assertThat(clientWith("test_abc").authorization()).isEqualTo("Basic dGVzdF9hYmM6");
        }

        @Test
        @DisplayName("키가 비어 있으면 호출 시점에 503 — 기동은 막지 않는다")
        void 키가_없으면_호출이_실패한다() {
            assertThatThrownBy(() -> clientWith("").authorization())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(PaymentErrorCode._PG_UNAVAILABLE);
        }
    }

    @Nested
    @DisplayName("Payment 객체 매핑")
    class Mapping {

        /**
         * 토스 문서의 <b>필드 정의</b>로 구성한 샘플이다 — 캡처한 실제 응답이 아니다.
         * 3단계에서 실제 200 을 받으면 그 원문으로 교체한다.
         * {@code card} 와 {@code mId} 는 우리가 매핑하지 않는 필드로, 무시되는지 확인하려고 넣었다.
         */
        private static final String DONE = """
                {
                  "mId": "tosspayments",
                  "version": "2024-06-01",
                  "paymentKey": "5EnNZRJGvaBX7zk2yd8ydw26XvwXkLrx9POLqKQjmAw4b0e1",
                  "orderId": "a3f1c8e2-0000-4000-8000-000000000001",
                  "orderName": "잔액 충전",
                  "status": "DONE",
                  "requestedAt": "2026-12-10T00:30:00+09:00",
                  "approvedAt": "2026-12-10T00:31:35+09:00",
                  "totalAmount": 10000,
                  "balanceAmount": 10000,
                  "currency": "KRW",
                  "method": "카드",
                  "type": "NORMAL",
                  "failure": null,
                  "card": { "issuerCode": "11", "approveNo": "00000000" }
                }""";

        private static final String ABORTED = """
                {
                  "paymentKey": "aborted_key",
                  "orderId": "a3f1c8e2-0000-4000-8000-000000000002",
                  "status": "ABORTED",
                  "totalAmount": 10000,
                  "balanceAmount": 0,
                  "currency": "KRW",
                  "approvedAt": null,
                  "method": null,
                  "failure": {
                    "code": "REJECT_CARD_COMPANY",
                    "message": "결제 승인이 거절되었습니다."
                  }
                }""";

        @Test
        @DisplayName("승인 응답을 매핑한다 — 날짜 오프셋·원문 보존·모르는 필드 무시")
        void 승인_응답() {
            TossPaymentResponse payment = clientWith("test_abc").parsePayment(DONE);

            assertThat(payment.status()).isEqualTo("DONE");
            assertThat(payment.isDone()).isTrue();
            assertThat(payment.totalAmount()).isEqualTo(10_000);
            assertThat(payment.balanceAmount()).isEqualTo(10_000);
            assertThat(payment.currency()).isEqualTo("KRW");
            assertThat(payment.method()).isEqualTo("카드");
            // ISO 8601 + 오프셋이 그대로 보존된다 (서버 TZ 로 뭉개지지 않는다)
            assertThat(payment.approvedAt())
                    .isEqualTo(OffsetDateTime.parse("2026-12-10T00:31:35+09:00"));
            // 원문을 들고 간다 — pg_transaction.raw_response 에 적는다
            assertThat(payment.rawBody()).isEqualTo(DONE);
            assertThat(payment.failure()).isNull();
        }

        @Test
        @DisplayName("승인 실패 응답의 failure 를 매핑한다 — failure_code 컬럼에 들어갈 값이다")
        void 실패_응답() {
            TossPaymentResponse payment = clientWith("test_abc").parsePayment(ABORTED);

            assertThat(payment.isDone()).isFalse();
            assertThat(payment.status()).isEqualTo("ABORTED");
            assertThat(payment.approvedAt()).isNull();
            assertThat(payment.failure()).isNotNull();
            assertThat(payment.failure().code()).isEqualTo("REJECT_CARD_COMPANY");
            assertThat(payment.failure().message()).isEqualTo("결제 승인이 거절되었습니다.");
        }
    }

    @Nested
    @DisplayName("404 분류")
    class NotFound {

        @Test
        @DisplayName("NOT_FOUND_PAYMENT 는 '거래 없음' 이다 — 정보이고 오류가 아니다")
        void 거래_없음() {
            String body = """
                    {"code":"NOT_FOUND_PAYMENT","message":"존재하지 않는 결제 정보 입니다."}""";

            assertThat(clientWith("test_abc").meansAbsent(body)).isTrue();
        }

        @Test
        @DisplayName("NOT_FOUND_MERCHANT 는 설정 오류다 — 같은 404 라도 '없음' 으로 넘기지 않는다")
        void 상점_거부() {
            // 상점이 거부하면 실제로 이 응답이 온다 (키와 엔드포인트가 안 맞는 경우).
            // 이전 구현은 404 를 전부 null 로 바꿔서 이걸 '주문 없음' 으로 읽었다
            String body = """
                    {"code":"NOT_FOUND_MERCHANT","message":"존재하지 않는 상점 정보 입니다."}""";

            assertThatThrownBy(() -> clientWith("test_abc").meansAbsent(body))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(PaymentErrorCode._PG_UNAVAILABLE);
        }
    }
}
