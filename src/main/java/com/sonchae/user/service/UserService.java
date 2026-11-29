package com.sonchae.user.service;

import com.sonchae.global.payload.code.error.UserErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.user.controller.dto.response.UserResponse;
import com.sonchae.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;

    public UserResponse getMe(Long userId) {
        return userMapper.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new GeneralException(UserErrorCode._USER_NOT_FOUND));
    }
}
