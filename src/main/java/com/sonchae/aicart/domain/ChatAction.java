package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.ChatActionType;
import java.util.List;

/**
 * LLM 이 고른 동작 하나 (검증 전).
 *
 * @param type    동작
 * @param targets 재료·알레르기·요리 이름 (동작에 따라. 없으면 빈 목록)
 * @param unsure  LLM 이 사용자 뜻을 짐작했다고 표시했으면 true (바꾸는 동작이면 코드가 묻는다)
 */
public record ChatAction(ChatActionType type, List<String> targets, boolean unsure) {

    public static ChatAction of(ChatActionType type, List<String> targets) {
        return of(type, targets, false);
    }

    public static ChatAction of(ChatActionType type, List<String> targets, boolean unsure) {
        return new ChatAction(type, List.copyOf(targets), unsure);
    }
}
