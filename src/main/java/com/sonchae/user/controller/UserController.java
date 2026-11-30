package com.sonchae.user.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.user.controller.dto.response.UserResponse;
import com.sonchae.user.controller.specification.UserSpecification;
import com.sonchae.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController implements UserSpecification {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getMe(@LoginUser Long userId) {
        return ResponseEntity.ok(userService.getMe(userId));
    }
}
