package com.sonchae.user.service;

import com.sonchae.aicart.mapper.AiCartDraftMapper;
import com.sonchae.allergen.mapper.UserAllergenMapper;
import com.sonchae.allergen.mapper.UserDietMapper;
import com.sonchae.cart.mapper.CartItemMapper;
import com.sonchae.global.payload.code.error.UserErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.notification.mapper.NotificationMapper;
import com.sonchae.notification.mapper.NotificationSettingMapper;
import com.sonchae.notification.mapper.RestockSubscriptionMapper;
import com.sonchae.search.service.RecentSearchService;
import com.sonchae.user.controller.dto.response.UserResponse;
import com.sonchae.user.mapper.UserMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final CartItemMapper cartItemMapper;
    private final AiCartDraftMapper aiCartDraftMapper;
    private final UserAllergenMapper userAllergenMapper;
    private final UserDietMapper userDietMapper;
    private final NotificationMapper notificationMapper;
    private final NotificationSettingMapper notificationSettingMapper;
    private final RestockSubscriptionMapper restockSubscriptionMapper;
    private final RecentSearchService recentSearchService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public UserResponse getMe(Long userId) {
        return userMapper.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new GeneralException(UserErrorCode._USER_NOT_FOUND));
    }

    /**
     * 회원 탈퇴. 회원 행은 개인정보만 비워 남기고, 개인 데이터(장바구니·AI 장보기·건강 정보·알림·최근 검색어)는 지운다.
     * 주문·결제·잔액·쿠폰 이력은 거래 기록이라 그대로 둔다.
     * 리프레시 토큰은 회원별로 찾을 수 없어 Redis 에 남지만, 탈퇴한 회원은 재발급이 거절된다 (AuthService.reissue).
     */
    @Transactional
    public void withdraw(Long userId) {
        if (userMapper.withdraw(userId, LocalDateTime.now(clock)) == 0) {
            throw new GeneralException(UserErrorCode._USER_NOT_FOUND);
        }
        cartItemMapper.deleteByUserId(userId);
        aiCartDraftMapper.deleteByUserId(userId);
        userAllergenMapper.deleteByUserId(userId);
        userDietMapper.deleteByUserId(userId);
        notificationMapper.deleteByUserId(userId);
        notificationSettingMapper.deleteByUserId(userId);
        restockSubscriptionMapper.deleteByUserId(userId);
        // Redis 는 롤백되지 않으므로 마지막에 지운다. 실패하면 탈퇴도 롤백돼 다시 시도할 수 있다
        recentSearchService.deleteAll(userId);
    }
}
