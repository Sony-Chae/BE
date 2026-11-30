package com.sonchae.auth.controller.dto.response;

public record DevTokenResponse(Long userId, String accessToken) {

    public static DevTokenResponse of(Long userId, String accessToken) {
        return new DevTokenResponse(userId, accessToken);
    }
}
