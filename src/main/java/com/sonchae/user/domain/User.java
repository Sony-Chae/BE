package com.sonchae.user.domain;

import com.sonchae.user.constants.Provider;
import com.sonchae.user.constants.Role;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class User {
    private Long id;
    private Provider provider;
    private String providerId;
    private String nickname;
    private String email;
    private String profileImageUrl;
    private Role role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
