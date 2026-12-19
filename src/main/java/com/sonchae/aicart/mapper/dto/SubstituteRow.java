package com.sonchae.aicart.mapper.dto;

import com.sonchae.aicart.constants.SubstituteKind;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_substitute 한 줄. covers·containedCovers 는 JSON 문자열 그대로 ({@link com.sonchae.aicart.service.AiCartResultStore} 가 바꾼다) */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class SubstituteRow {
    private String menuKey;
    private Long productId;
    private SubstituteKind kind;
    private String covers;
    private String containedCovers;
    private String promptVersion;
    private String model;

    public static SubstituteRow of(String menuKey, Long productId, SubstituteKind kind, String covers, String containedCovers,
                                   String promptVersion, String model) {
        return new SubstituteRow(menuKey, productId, kind, covers, containedCovers, promptVersion, model);
    }
}
