package com.sonchae.payment.toss;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param secretKey API 개별 연동 시크릿 키 — {@code test_sk_} / {@code live_sk_}.
 *                  <b>서버에서만 쓴다</b> — 응답으로 내려주거나 로그에 찍지 않는다.
 *                  <p>클라이언트 키와 <b>세트로</b> 써야 한다. 프론트는 짝인 {@code test_ck_} 를 쓰며,
 *                  주문서형 키({@code test_gck_})를 섞으면 {@code INVALID_API_KEY} 가 난다.
 *                  <p>주문서형 키({@code gsk}/{@code gck})는 전자결제 신청 이후에만 발급된다.
 *                  신청 전에는 개별 연동 키만 받을 수 있어 이쪽을 쓴다.
 *                  <p>상점의 API 버전은 고정이다 — 토스가 새 버전을 내도 바뀌지 않고
 *                  개발자센터에서 수동으로만 올린다. 우리 상점은 {@code 2024-06-01} 이고
 *                  응답의 {@code version} 으로 확인한다.
 */
@ConfigurationProperties(prefix = "toss")
public record TossProperties(String secretKey) {
}
