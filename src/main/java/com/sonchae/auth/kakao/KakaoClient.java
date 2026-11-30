package com.sonchae.auth.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.sonchae.global.payload.code.error.AuthErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.net.http.HttpClient;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;


@Slf4j
@Component
@EnableConfigurationProperties(KakaoProperties.class)
public class KakaoClient {

    private static final String TOKEN_URI = "https://kauth.kakao.com/oauth/token";
    private static final String USER_INFO_URI = "https://kapi.kakao.com/v2/user/me";

    private final KakaoProperties properties;
    private final RestClient restClient = RestClient.builder()
            .requestFactory(timeoutFactory())
            .build();

    public KakaoClient(KakaoProperties properties) {
        this.properties = properties;
    }

    private static JdkClientHttpRequestFactory timeoutFactory() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    public KakaoUserInfo getUserInfo(String authorizationCode) {
        String accessToken = exchangeToken(authorizationCode);
        try {
            KakaoUserInfo userInfo = restClient.get()
                    .uri(USER_INFO_URI)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(KakaoUserInfo.class);
            if (userInfo == null || userInfo.id() == null) {
                throw new GeneralException(AuthErrorCode._KAKAO_UNAVAILABLE);
            }
            return userInfo;
        } catch (RestClientException e) {
            log.error("카카오 회원 정보 조회 실패", e);
            throw new GeneralException(AuthErrorCode._KAKAO_UNAVAILABLE, e);
        }
    }

    private String exchangeToken(String authorizationCode) {
        if (!StringUtils.hasText(properties.clientId())) {
            throw new IllegalStateException("KAKAO_CLIENT_ID 가 설정되지 않았습니다 (.env 확인)");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", properties.clientId());
        form.add("redirect_uri", properties.redirectUri());
        form.add("code", authorizationCode);
        if (StringUtils.hasText(properties.clientSecret())) {
            form.add("client_secret", properties.clientSecret());
        }

        try {
            TokenResponse response = restClient.post()
                    .uri(TOKEN_URI)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(TokenResponse.class);
            if (response == null || !StringUtils.hasText(response.accessToken())) {
                throw new GeneralException(AuthErrorCode._KAKAO_UNAVAILABLE);
            }
            return response.accessToken();
        } catch (HttpClientErrorException e) {
            // 만료·재사용된 인가 코드(KOE320), redirect_uri 불일치(KOE006) 등은 400 으로 온다
            log.warn("카카오 토큰 교환 실패: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new GeneralException(AuthErrorCode._KAKAO_LOGIN_FAILED, e);
        } catch (RestClientException e) {
            log.error("카카오 토큰 교환 실패", e);
            throw new GeneralException(AuthErrorCode._KAKAO_UNAVAILABLE, e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenResponse(@JsonProperty("access_token") String accessToken) {
    }
}
