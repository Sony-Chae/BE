package com.sonchae.notification.mapper.dto;

/** 재입고 알림을 받을 신청자 1명과 알림 문구에 넣을 상품명 */
public record RestockTargetRow(
        Long userId,
        String productName
) {
}
