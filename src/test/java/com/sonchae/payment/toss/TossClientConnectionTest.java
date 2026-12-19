package com.sonchae.payment.toss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/**
 * <b>실제 토스를 호출한다.</b> 네트워크와 키가 필요하므로 키가 없으면 건너뛴다.
 *
 * <p>여기서 확인하는 것은 <b>우리 상점이 그 엔드포인트를 호출할 수 있는지</b>다.
 * 토스는 "거래 없음" 과 "상점 거부" 를 모두 404 로 주기 때문에
 * HTTP 상태가 아니라 <b>에러 코드</b>를 봐야 구분된다.
 *
 * <p>{@code .env} 는 OS 환경변수가 아니라 Spring property source 라서
 * {@code @EnabledIfEnvironmentVariable} 로는 못 걸고 값을 읽어 직접 판단한다.
 */
@SpringBootTest
@DisplayName("토스 엔드포인트 권한 (외부 네트워크)")
class TossClientConnectionTest {

    @Autowired TossClient tossClient;

    @Value("${toss.secret-key:}") String secretKey;

    @Test
    @DisplayName("paymentKey 조회는 호출된다 — 없는 키면 NOT_FOUND_PAYMENT 로 비어 있음")
    void paymentKey_조회_권한() {
        assumeTrue(StringUtils.hasText(secretKey), "TOSS_SECRET_KEY 가 없어 건너뛴다");

        Optional<TossPaymentResponse> found =
                tossClient.findByPaymentKey("never_used_" + UUID.randomUUID());

        // 상점이 거부되면 meansAbsent 가 예외를 던지므로, 여기 도달한 것 자체가
        // "우리 키로 이 엔드포인트를 호출할 수 있다" 는 뜻이다
        assertThat(found).isEmpty();
    }

    /**
     * 키 패밀리가 바뀌면 호출할 수 있는 엔드포인트도 바뀐다.
     * 주문서형 키({@code gsk})로는 이 엔드포인트가 {@code NOT_FOUND_MERCHANT} 로 막혀 있었고,
     * 개별 연동 키({@code sk})로 바꾸면서 열렸다. 다시 {@code gsk} 로 돌아가면 이 테스트가 깨져서 알려준다.
     *
     * <p>우리는 아직 이 경로를 쓰지 않는다 — 쓸 수 있다는 사실만 고정해 둔다.
     */
    @Test
    @DisplayName("orderId 조회는 sk 로 호출된다 — 없는 주문번호면 NOT_FOUND_PAYMENT")
    void orderId_조회_권한() {
        assumeTrue(StringUtils.hasText(secretKey), "TOSS_SECRET_KEY 가 없어 건너뛴다");

        String body = RestClient.create().get()
                .uri("https://api.tosspayments.com/v1/payments/orders/{orderId}", UUID.randomUUID())
                .header("Authorization", "Basic " + Base64.getEncoder()
                        .encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8)))
                .exchange((req, res) -> new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8));

        // "상점 없음"이 아니라 "거래 없음"이 온다 — 호출 자체는 받아들여졌다는 뜻이다
        assertThat(body).contains("NOT_FOUND_PAYMENT");
    }
}
