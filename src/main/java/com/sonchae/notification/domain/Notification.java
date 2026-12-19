package com.sonchae.notification.domain;

import com.sonchae.notification.constants.NotificationType;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회원이 받은 알림 1건. */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Notification {

    private Long id;
    private Long userId;
    private NotificationType type;
    private String title;
    private String message;
    /** 눌렀을 때 갈 대상 id. 뜻은 type 마다 다르다 */
    private Long targetId;
    /** null 이면 안 읽음 */
    private LocalDateTime readAt;
    private LocalDateTime createdAt;

    public static Notification restock(Long userId, Long productId, String productName, LocalDateTime now) {
        return Notification.builder()
                .userId(userId)
                .type(NotificationType.RESTOCK)
                .title("재입고 알림")
                .message("'" + productName + "' 상품이 다시 들어왔어요.")
                .targetId(productId)
                .createdAt(now)
                .build();
    }

    /** @param ready true 면 준비 끝, false 면 실패 */
    public static Notification aiCartDraft(Long userId, Long draftId, String menus, boolean ready, LocalDateTime now) {
        return Notification.builder()
                .userId(userId)
                .type(ready ? NotificationType.AI_CART_DRAFT_READY : NotificationType.AI_CART_DRAFT_FAILED)
                .title(ready ? "장바구니 준비 완료" : "장바구니 준비 실패")
                .message(ready ? menus + " 장바구니가 준비됐어요." : menus + " 장바구니를 준비하지 못했어요. 다시 요청해 주세요.")
                .targetId(draftId)
                .createdAt(now)
                .build();
    }

    public boolean isRead() {
        return readAt != null;
    }
}
