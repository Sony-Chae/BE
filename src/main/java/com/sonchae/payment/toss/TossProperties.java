package com.sonchae.payment.toss;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param secretKey API 개별 연동 시크릿 키 — {@code test_sk_} / {@code live_sk_}.
 *                  <b>서버에서만 쓴다</b> — 응답으로 내려주거나 로그에 찍지 않는다.
 *                  <p>클라이언트 키와 <b>세트로</b> 써야 한다. 프론트는 짝인 {@code test_ck_} 를 쓰며,
 *                  주문서형 키({@code test_gck_})를 섞으면 {@code INVALID_API_KEY} 가 난다.
 *                  <p>주문서형 키({@code gsk}/{@code gck})는 전자결제 신청 이후에만 발급된다.
 *                  신청 전에는 개별 연동 키만 받을 수 있어 이쪽을 쓴다.
 */
@ConfigurationProperties(prefix = "toss")
public record TossProperties(String secretKey) {
}
