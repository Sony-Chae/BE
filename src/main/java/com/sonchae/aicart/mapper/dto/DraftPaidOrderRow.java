package com.sonchae.aicart.mapper.dto;

/** 결제된 초안과 그 주문 (orders.ai_cart_draft_id + status = PAID) */
public record DraftPaidOrderRow(Long draftId, Long orderId) {
}
