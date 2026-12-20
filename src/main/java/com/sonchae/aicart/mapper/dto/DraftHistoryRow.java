package com.sonchae.aicart.mapper.dto;

import com.sonchae.aicart.constants.DraftStatus;
import java.time.LocalDateTime;

/**
 * 내역 한 줄의 초안 부분 (메뉴·금액은 따로 읽어 붙인다).
 *
 * @param requestMessage 요청 문장. 이 칸 전에 만든 초안은 null
 */
public record DraftHistoryRow(Long draftId, DraftStatus status, String requestMessage, LocalDateTime createdAt) {
}
