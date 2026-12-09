package com.sonchae.payment.toss;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param secretKey 주문서형·결제창형(V2 위젯)용 General Secret Key — {@code test_gsk_} / {@code live_gsk_}.
 *                  <b>서버에서만 쓴다</b> — 응답으로 내려주거나 로그에 찍지 않는다.
 *                  <p>클라이언트 키와 <b>세트로</b> 써야 한다. 프론트는 짝인 {@code test_gck_} 를 쓰며,
 *                  {@code test_ck_}(개별연동용)를 섞으면 {@code INVALID_API_KEY} 가 난다.
 *                  <p>gsk 는 API 버전이 {@code 2024-06-01} 로 고정이라 응답 모양이 바뀌지 않는다.
 */
@ConfigurationProperties(prefix = "toss")
public record TossProperties(String secretKey) {
}
