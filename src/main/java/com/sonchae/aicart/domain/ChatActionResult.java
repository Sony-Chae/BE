package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.ChatActionStatus;
import com.sonchae.aicart.constants.ChatActionType;
import java.util.List;

/**
 * 동작 하나의 처리 결과.
 *
 * @param type    동작
 * @param status  처리
 * @param targets 장바구니에서 찾은 대상 (재료는 칸의 재료 이름, 알레르기는 23종 이름, 요리는 요리 이름)
 * @param missing 찾지 못한 대상 (사용자가 말한 그대로)
 * @param slotId  다른 상품 보기·재료별로 보기면 그 칸 (화면이 후보·재료별로 보기를 연다), 아니면 null
 */
public record ChatActionResult(ChatActionType type, ChatActionStatus status, List<String> targets, List<String> missing, Long slotId) {

    public static ChatActionResult of(ChatActionType type, ChatActionStatus status, List<String> targets, List<String> missing) {
        return new ChatActionResult(type, status, List.copyOf(targets), List.copyOf(missing), null);
    }

    public static ChatActionResult alternatives(String target, Long slotId) {
        return ofSlot(ChatActionType.ALTERNATIVES, target, slotId);
    }

    /** 칸을 여는 안내 (다른 상품 보기·재료별로 보기) */
    public static ChatActionResult ofSlot(ChatActionType type, String target, Long slotId) {
        return new ChatActionResult(type, ChatActionStatus.INFO, List.of(target), List.of(), slotId);
    }

    /**
     * 더한 재료 중 담을 상품을 못 찾은 것 (noProduct) 을 따로 떼어 낸다: 찾은 것은 그대로, 못 찾은 것은 NO_PRODUCT 결과로.
     * 해당 재료가 없으면 이 결과 하나만 돌려준다
     */
    public List<ChatActionResult> splitNoProduct(List<String> noProduct) {
        List<String> none = targets.stream().filter(noProduct::contains).toList();
        if (type != ChatActionType.INCLUDE || status != ChatActionStatus.APPLIED || none.isEmpty()) {
            return List.of(this);
        }
        List<String> rest = targets.stream().filter(t -> !noProduct.contains(t)).toList();
        ChatActionResult failed = new ChatActionResult(type, ChatActionStatus.NO_PRODUCT, none, List.of(), null);
        return rest.isEmpty() && missing.isEmpty() ? List.of(failed)
                : List.of(new ChatActionResult(type, rest.isEmpty() ? ChatActionStatus.NOT_FOUND : status, rest, missing, slotId), failed);
    }

    /** 적용 대신 물어보기로 바꾼다 */
    public ChatActionResult proposed() {
        return status == ChatActionStatus.APPLIED ? new ChatActionResult(type, ChatActionStatus.PROPOSED, targets, missing, slotId) : this;
    }
}
