package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.DraftNoticeType;
import java.util.List;

/**
 * 초안 안내 문구 하나. 초안 상태에서만 만든다 (근거 없는 문장을 만들지 않는다).
 *
 * @param draftMenuId 어느 메뉴의 안내인지. 메뉴와 상관없으면 null
 * @param slotIds     관련 칸 (화면이 강조할 곳)
 * @param productId   관련 상품. 없으면 null
 */
public record DraftNotice(DraftNoticeType type, Long draftMenuId, List<Long> slotIds, Long productId, String text) {

    public static DraftNotice of(DraftNoticeType type, Long draftMenuId, List<Long> slotIds, Long productId, String text) {
        return new DraftNotice(type, draftMenuId, List.copyOf(slotIds), productId, text);
    }
}
