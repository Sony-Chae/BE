package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.DraftItemGrade;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.domain.DraftNotices.ItemBasis;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "초안에 담긴 상품 (재료 칸마다 추천 상품 하나)")
public record DraftItemResponse(
        @Schema(description = "상품 id", example = "5120") Long productId,
        @Schema(description = "상품명", example = "된장찌개양념") String name,
        @Schema(description = "정가", example = "3980") Integer price,
        @Schema(description = "실제 판매가 (할인 중이면 할인가)", example = "3580") Integer salePrice,
        @Schema(description = "할인율. 할인 중이 아니면 null", example = "10") Integer discountRate,
        @Schema(description = "이미지 URL") String imageUrl,
        @Schema(description = "용량", example = "150g") String capacity,
        @Schema(description = "READY_MEAL(완제품) | PARTIAL(여러 재료를 대신하는 양념·묶음) | SINGLE(재료 하나)", example = "PARTIAL")
        DraftItemKind kind,
        @Schema(description = "사용자가 고른 상품 (다시 계산해도 안 바뀐다)", example = "false") boolean pinned,
        @Schema(description = "수량", example = "1") int quantity,
        @Schema(description = "이 상품이 덮는 칸 (완전 대신함). 완제품·일부면 \"~ 대신\" 으로 보인다", example = "[11, 12, 13]")
        List<Long> slotIds,
        @Schema(description = "판정. REPRESENTATIVE(대표) | MATCH(맞음) | AMBIGUOUS(애매: 비슷한 요리·기준에서 조금 벗어남). 모르면 null",
                example = "MATCH") DraftItemGrade grade,
        @Schema(description = "대신할 상품이 원래 무슨 요리용인지 (애매 상품의 안내에 쓴다). 없으면 null", example = "인도 마크니 카레")
        String originalDish,
        @Schema(description = "이 상품에 들어 있지만 따로 담는 칸 (들어 있음: 따로 넣으면 더 채워진다, 빼도 된다)", example = "[15]")
        List<Long> containedSlotIds,
        @Schema(description = "100g(ml)당 열량 kcal. 영양성분에서 읽지 못하면 null", example = "183") Integer kcalPer100
) {
    public static DraftItemResponse of(DraftView.ItemView item, IngredientCandidateRow product, ItemBasis basis) {
        return new DraftItemResponse(item.productId(), item.name(),
                product == null ? null : product.getPrice(), product == null ? null : product.getSalePrice(),
                product == null ? null : product.getDiscountRate(), product == null ? null : product.getImageUrl(),
                product == null ? null : product.getCapacity(), item.kind(), item.pinned(), item.quantity(), item.slotIds(),
                basis == null ? null : basis.grade(), basis == null ? null : basis.originalDish(),
                basis == null ? List.of() : basis.containedSlotIds(), product == null ? null : product.getKcalPer100());
    }
}
