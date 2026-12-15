package com.sonchae.notification.constants;

/** 알림 종류. notification.type 에 들어간다. 프론트는 이 값으로 눌렀을 때 갈 화면을 정한다. */
public enum NotificationType {
    /** 신청한 상품의 재입고. targetId 는 상품 id */
    RESTOCK
}
