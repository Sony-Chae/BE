package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.CartMergePolicy;
import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.aicart.controller.dto.response.CartConflictItem;
import com.sonchae.aicart.domain.Draft;
import com.sonchae.aicart.domain.DraftItem;
import com.sonchae.aicart.exception.DraftCartConflictException;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.cart.domain.CartItem;
import com.sonchae.cart.mapper.CartItemMapper;
import com.sonchae.cart.mapper.dto.CartItemRow;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 초안 담기: 초안의 상품을 장바구니(cart_item)로 넘기고 초안을 COMMITTED 로 바꾼다. 한 트랜잭션이라 일부만 담기지 않고,
 * 초안 상태를 "작성 중 + 본 버전" 일 때만 바꾸니 두 번 눌러도 한 번만 담긴다.
 * <p>재고는 장바구니 담기와 같은 규칙으로 검증만 한다 (담을 수량 ≤ 재고). 실제 차감은 결제에서.
 */
@Service
@RequiredArgsConstructor
public class AiCartDraftCommitService {

    private final AiCartDraftStore draftStore;
    private final CartItemMapper cartItemMapper;

    @Transactional
    public CartResponse commit(Long userId, Long draftId, DraftCommitRequest request) {
        Draft draft = draftStore.load(userId, draftId);
        if (draft.status() != DraftStatus.DRAFTING) {
            throw new GeneralException(AiCartErrorCode._DRAFT_NOT_READY);
        }
        if (draft.version() != request.version()) {
            throw new GeneralException(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        }
        Map<Long, Integer> quantities = new LinkedHashMap<>(); // 메뉴 둘에 같은 상품이면 합친다
        for (Draft.Menu menu : draft.menus()) {
            for (DraftItem item : menu.items()) {
                quantities.merge(item.productId(), item.quantity(), Integer::sum);
            }
        }
        if (quantities.isEmpty()) {
            throw new GeneralException(AiCartErrorCode._EMPTY_DRAFT);
        }

        Map<Long, CartItemRow> inCart = cartItemMapper.findAllByUserId(userId).stream()
                .filter(row -> quantities.containsKey(row.productId()))
                .collect(Collectors.toMap(CartItemRow::productId, Function.identity()));
        CartMergePolicy policy = request.onExisting();
        if (!inCart.isEmpty() && policy == null) {
            throw new DraftCartConflictException(inCart.values().stream()
                    .map(row -> CartConflictItem.of(row.productId(), row.productName(), row.quantity(), quantities.get(row.productId())))
                    .toList());
        }

        draftStore.markCommitted(draftId, request.version()); // 먼저 초안 행을 잡는다: 동시에 눌러도 하나만 지나간다
        quantities.forEach((productId, quantity) -> {
            CartItemRow existing = inCart.get(productId);
            if (existing != null && policy == CartMergePolicy.REPLACE) {
                requireStock(existing.stockQuantity(), quantity);
                cartItemMapper.updateQuantity(existing.cartItemId(), userId, quantity);
                return;
            }
            int stock = existing != null ? existing.stockQuantity() : cartItemMapper.findStockQuantity(productId)
                    .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));
            requireStock(stock, quantity);
            cartItemMapper.upsert(CartItem.create(userId, productId, quantity)); // 이미 있으면 수량이 더해진다 (ADD)
        });
        return CartResponse.from(cartItemMapper.findAllByUserId(userId));
    }

    /** 장바구니 담기와 같은 규칙: 이번에 담을 수량만 재고와 비교한다 */
    private static void requireStock(int stock, int quantity) {
        if (stock < quantity) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }
    }
}
