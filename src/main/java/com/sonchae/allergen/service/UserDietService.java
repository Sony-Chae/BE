package com.sonchae.allergen.service;

import com.sonchae.allergen.controller.dto.request.UserDietUpdateRequest;
import com.sonchae.allergen.controller.dto.response.UserDietResponse;
import com.sonchae.allergen.mapper.UserDietMapper;
import com.sonchae.global.payload.code.error.UserErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 식단 설정 (마이페이지 건강 정보의 "다이어트 중"). AI 장바구니가 새 초안의 기본 조건으로 읽는다. 저장한 적 없으면 꺼짐 */
@Service
@RequiredArgsConstructor
public class UserDietService {

    private final UserDietMapper userDietMapper;
    private final UserMapper userMapper;

    @Transactional(readOnly = true)
    public UserDietResponse get(Long userId) {
        checkUser(userId);
        return UserDietResponse.of(isLowCalorie(userId));
    }

    @Transactional
    public UserDietResponse update(Long userId, UserDietUpdateRequest request) {
        checkUser(userId);
        userDietMapper.upsert(userId, request.lowCalorie());
        return UserDietResponse.of(request.lowCalorie());
    }

    /** 다른 기능(AI 장바구니)이 기본 조건으로 쓴다 */
    @Transactional(readOnly = true)
    public boolean isLowCalorie(Long userId) {
        return Boolean.TRUE.equals(userDietMapper.findLowCalorie(userId));
    }

    private void checkUser(Long userId) {
        if (userMapper.findById(userId).isEmpty()) {
            throw new GeneralException(UserErrorCode._USER_NOT_FOUND);
        }
    }
}
