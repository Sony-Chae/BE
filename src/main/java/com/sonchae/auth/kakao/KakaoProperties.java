package com.sonchae.auth.kakao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param clientId     카카오 앱 REST API 키
 * @param clientSecret 카카오 앱에서 Client Secret 을 활성화한 경우에만 필요 (없으면 빈 값)
 * @param redirectUri  프론트가 인가 코드를 받는 주소. 인가 요청 때와 토큰 교환 때 값이 같아야 한다
 */
@ConfigurationProperties(prefix = "kakao")
public record KakaoProperties(String clientId, String clientSecret, String redirectUri) {
}
