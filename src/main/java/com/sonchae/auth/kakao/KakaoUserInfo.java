package com.sonchae.auth.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** GET https://kapi.kakao.com/v2/user/me 응답 중 사용하는 필드. 동의하지 않은 항목은 null. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record KakaoUserInfo(
        Long id,
        @JsonProperty("kakao_account") KakaoAccount kakaoAccount
) {

    public String email() {
        return kakaoAccount == null ? null : kakaoAccount.email();
    }

    public String nickname() {
        return profile() == null ? null : profile().nickname();
    }

    public String profileImageUrl() {
        return profile() == null ? null : profile().profileImageUrl();
    }

    private Profile profile() {
        return kakaoAccount == null ? null : kakaoAccount.profile();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record KakaoAccount(String email, Profile profile) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Profile(
            String nickname,
            @JsonProperty("profile_image_url") String profileImageUrl
    ) {
    }
}
