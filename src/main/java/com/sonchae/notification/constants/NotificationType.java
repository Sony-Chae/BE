package com.sonchae.notification.constants;

/** 알림 종류. notification.type 에 들어간다. 프론트는 이 값으로 눌렀을 때 갈 화면을 정한다. */
public enum NotificationType {
    /** 신청한 상품의 재입고. targetId 는 상품 id */
    RESTOCK,
    /** AI 장바구니 초안 준비 끝 (처음 보는 메뉴라 백그라운드에서 만든 것). targetId 는 초안 id */
    AI_CART_DRAFT_READY,
    /** AI 장바구니 초안 준비 실패. targetId 는 초안 id */
    AI_CART_DRAFT_FAILED
}
