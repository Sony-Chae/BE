package com.sonchae.notification.service;

import com.sonchae.global.payload.code.error.NotificationErrorCode;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.notification.controller.dto.response.RestockSubscriptionResponse;
import com.sonchae.notification.domain.Notification;
import com.sonchae.notification.mapper.NotificationMapper;
import com.sonchae.notification.mapper.RestockSubscriptionMapper;
import com.sonchae.stock.mapper.StockMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 재입고 알림 신청과 생성.
 *
 * 신청과 입고가 모두 재고 행을 먼저 잠근다. 잠그지 않으면 "품절 확인 → 입고 완료 → 신청 저장" 순서로 엇갈렸을 때
 * 이미 들어온 상품을 계속 기다리는 신청이 남는다.
 */
@Service
@RequiredArgsConstructor
public class RestockNotificationService {

    private static final int INSERT_CHUNK = 1_000;

    private final RestockSubscriptionMapper restockSubscriptionMapper;
    private final NotificationMapper notificationMapper;
    private final StockMapper stockMapper;
    private final NotificationSettingService notificationSettingService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** @param userId 비로그인이면 null (항상 신청 안 함) */
    @Transactional(readOnly = true)
    public RestockSubscriptionResponse getSubscription(Long userId, Long productId) {
        return RestockSubscriptionResponse.of(productId,
                userId != null && restockSubscriptionMapper.exists(userId, productId));
    }

    /** 품절 상품만 신청할 수 있다. 재고가 있거나 이미 신청했거나 알림을 꺼 두었으면 409 */
    @Transactional
    public RestockSubscriptionResponse subscribe(Long userId, Long productId) {
        int quantity = stockMapper.findQuantityForShare(productId)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));
        if (quantity > 0)
            throw new GeneralException(StockErrorCode._STOCK_AVAILABLE);

        if (!notificationSettingService.isEnabled(userId)) // 받아 주면 오지 않을 알림을 기다리게 된다
            throw new GeneralException(NotificationErrorCode._NOTIFICATION_DISABLED);

        try {
            restockSubscriptionMapper.insert(userId, productId);
        } catch (DuplicateKeyException e) {
            throw new GeneralException(StockErrorCode._RESTOCK_ALREADY_SUBSCRIBED);
        }
        return RestockSubscriptionResponse.of(productId, true);
    }

    /** 신청하지 않았어도 성공으로 본다 */
    @Transactional
    public void unsubscribe(Long userId, Long productId) {
        restockSubscriptionMapper.delete(userId, productId);
    }

    /**
     * 입고 트랜잭션 안에서 신청자마다 알림을 만들고 신청을 끝낸다. 입고가 롤백되면 알림도 함께 사라진다.
     * 알림을 꺼 둔 회원은 알림 없이 신청만 끝난다.
     *
     * @return 알림을 받은 회원 수
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int notifyRestocked(Long productId) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Notification> notifications = restockSubscriptionMapper.findTargets(productId).stream()
                .map(target -> Notification.restock(target.userId(), productId, target.productName(), now))
                .toList();
        restockSubscriptionMapper.deleteByProductId(productId);
        if (notifications.isEmpty()) return 0;

        for (int from = 0; from < notifications.size(); from += INSERT_CHUNK) {
            notificationMapper.insertAll(notifications.subList(from, Math.min(from + INSERT_CHUNK, notifications.size())));
        }
        eventPublisher.publishEvent(NotificationsCreatedEvent.from(notifications));
        return notifications.size();
    }
}
