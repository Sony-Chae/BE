package com.sonchae.user.controller.dto.response;

import com.sonchae.user.constants.Provider;
import com.sonchae.user.constants.Role;
import com.sonchae.user.domain.User;

public record UserResponse(Long userId, Provider provider, String nickname, String email,
                           String profileImageUrl, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getProvider(), user.getNickname(), user.getEmail(),
                user.getProfileImageUrl(), user.getRole());
    }
}
