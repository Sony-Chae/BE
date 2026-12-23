package com.sonchae.user.controller;

import com.sonchae.auth.controller.support.RefreshTokenCookie;
import com.sonchae.global.security.LoginUser;
import com.sonchae.user.controller.dto.response.UserResponse;
import com.sonchae.user.controller.specification.UserSpecification;
import com.sonchae.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController implements UserSpecification {

    private final UserService userService;
    private final RefreshTokenCookie refreshTokenCookie;

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getMe(@LoginUser Long userId) {
        return ResponseEntity.ok(userService.getMe(userId));
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> withdraw(@LoginUser Long userId) {
        userService.withdraw(userId);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.delete())
                .build();
    }
}
