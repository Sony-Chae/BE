package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.DraftStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Set;

@Schema(description = "AI 장바구니 초안")
public record DraftResponse(
        @Schema(description = "초안 id", example = "1") Long draftId,
        @Schema(description = "PREPARING(처음 계산 중: 끝나면 알림) | DRAFTING(작성 중) | FAILED(준비 실패: 다시 요청)", example = "DRAFTING")
        DraftStatus status,
        @Schema(description = "다음 변경 요청에 보낼 버전", example = "1") long version,
        @Schema(description = "이 대화에 적용한 알레르기 id (이름은 알레르기 목록 API)", example = "[5]") Set<Long> allergenIds,
        @Schema(description = "열량 낮게 (다이어트 중). 켜면 같은 재료의 상품 중 100g당 열량 표시가 낮은 쪽을 고른다 (SET_LOW_CALORIE)", example = "false")
        boolean lowCalorie,
        @Schema(description = "메뉴마다 재료와 담긴 상품") List<DraftMenuResponse> menus,
        @Schema(description = "안내 문구") List<DraftNoticeResponse> notices,
        @Schema(description = "이번 변경에서 알레르기·품절로 뺀 고정 상품 (변경 응답에서만, 아니면 빈 목록)", example = "[]")
        List<Long> removedPinnedProductIds,
        @Schema(description = "이번 변경에서 빠진 상품과 이유 (변경 응답에서만, 아니면 빈 목록)")
        List<DraftRemovedItemResponse> removedItems,
        @Schema(description = "이번 변경에서 새로 담긴 상품 id (변경 응답에서만, 아니면 빈 목록)", example = "[5120]")
        List<Long> addedProductIds,
        @Schema(description = "이 초안으로 결제한 주문 id (조회 응답에서만). 있으면 결제된 초안이라 바꾸기·대화·담기가 409 (AICART409-DRAFT_PAID) — "
                + "바꾸려면 복제한다 (POST /{draftId}/copy)", example = "1664", nullable = true)
        Long paidOrderId
) {
    public static DraftResponse of(Long draftId, DraftStatus status, long version, Set<Long> allergenIds, boolean lowCalorie,
                                   List<DraftMenuResponse> menus, List<DraftNoticeResponse> notices,
                                   List<Long> removedPinnedProductIds, List<DraftRemovedItemResponse> removedItems,
                                   List<Long> addedProductIds) {
        return new DraftResponse(draftId, status, version, Set.copyOf(allergenIds), lowCalorie, List.copyOf(menus), List.copyOf(notices),
                List.copyOf(removedPinnedProductIds), List.copyOf(removedItems), List.copyOf(addedProductIds), null);
    }

    public DraftResponse withPaidOrderId(Long paidOrderId) {
        return new DraftResponse(draftId, status, version, allergenIds, lowCalorie, menus, notices, removedPinnedProductIds, removedItems,
                addedProductIds, paidOrderId);
    }
}
