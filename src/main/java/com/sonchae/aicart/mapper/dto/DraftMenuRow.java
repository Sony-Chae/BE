package com.sonchae.aicart.mapper.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_cart_draft_menu 한 줄 */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DraftMenuRow {
    private Long id;
    private Long draftId;
    private String menuKey;
    private String menuName;
    private Boolean readyMealAllowed;

    public static DraftMenuRow forInsert(Long draftId, String menuKey, String menuName) {
        return new DraftMenuRow(null, draftId, menuKey, menuName, true);
    }
}
