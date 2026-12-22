package com.sonchae.aicart.mapper.dto;

import com.sonchae.aicart.constants.DraftStatus;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_cart_draft 한 줄. 처음엔 준비 중 (PREPARING) */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DraftRow {
    private Long id;
    private Long userId;
    private DraftStatus status;
    private Long version;
    private Boolean lowCalorie;

    public static DraftRow forInsert(Long userId, boolean lowCalorie) {
        return new DraftRow(null, userId, DraftStatus.PREPARING, 0L, lowCalorie);
    }

    /** 복제본: 계산할 것이 없어 바로 작성 중 */
    public static DraftRow forCopy(Long userId, boolean lowCalorie) {
        return new DraftRow(null, userId, DraftStatus.DRAFTING, 0L, lowCalorie);
    }
}
