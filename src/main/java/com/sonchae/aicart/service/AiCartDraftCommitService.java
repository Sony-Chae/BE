package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.DraftCommitMode;
import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.aicart.domain.Draft;
import com.sonchae.aicart.domain.DraftItem;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.cart.domain.CartItem;
import com.sonchae.cart.mapper.CartItemMapper;
import com.sonchae.cart.service.CartService;
import com.sonchae.cart.mapper.dto.CartItemRow;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.ArrayList;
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
 * 본 버전 그대로일 때만 바꾸니 (담으면 버전이 오른다) 두 번 눌러도 한 번만 담긴다.
 * <p>담은 뒤에도 초안을 고치고 다시 담을 수 있다 (2026-12-21). 다시 담을 때 같은 요리로 담아 둔 상품을 그대로 두고 더 담을지
 * (ADD) 빼고 바꿀지 (REPLACE) 는 요청이 정한다. 같은 요리는 menu_key 로 본다 (다른 초안이 같은 요리로 담은 것도).
 * <p>담은 상품마다 그 요리를 남긴다 (cart_item_ai_menu). 이미 장바구니에 있던 상품은 묻지 않고 그 행에 요리를 더한다
 * (직접 담은 상품이면 채소니 묶음으로, 다른 요리가 담은 상품이면 공통으로). 수량은 더하지 않고, 초안 수량보다 적을 때만
 * 초안 수량으로 올린다 (2026-12-21 사용자 결정).
 * <p>재고는 장바구니 담기와 같은 규칙으로 검증만 한다 (담을 수량 ≤ 재고). 실제 차감은 결제에서.
 */
@Service
@RequiredArgsConstructor
public class AiCartDraftCommitService {

    private final AiCartDraftStore draftStore;
    private final CartItemMapper cartItemMapper;
    private final CartService cartService;

    @Transactional
    public CartResponse commit(Long userId, Long draftId, DraftCommitRequest request) {
        Draft draft = draftStore.load(userId, draftId);
        if (!draft.status().editable()) { // 담은 뒤에도 (고쳤든 아니든) 다시 담을 수 있다
            throw new GeneralException(AiCartErrorCode._DRAFT_NOT_READY);
        }
        draftStore.requireUnpaid(draftId);
        if (draft.version() != request.version()) {
            throw new GeneralException(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        }
        Map<Long, Integer> quantities = new LinkedHashMap<>(); // 메뉴 둘에 같은 상품이면 합친다
        Map<Long, List<Long>> menusOfProduct = new LinkedHashMap<>(); // 장바구니 묶음: 메뉴 둘이 같은 상품이면 둘 다 (공통)
        for (Draft.Menu menu : draft.menus()) {
            for (DraftItem item : menu.items()) {
                quantities.merge(item.productId(), item.quantity(), Integer::sum);
                menusOfProduct.computeIfAbsent(item.productId(), k -> new ArrayList<>()).add(menu.id());
            }
        }
        if (quantities.isEmpty()) {
            throw new GeneralException(AiCartErrorCode._EMPTY_DRAFT);
        }

        draftStore.markCommitted(draftId, request.version()); // 먼저 초안 행을 잡는다: 동시에 눌러도 하나만 지나간다
        if (request.modeOrDefault() == DraftCommitMode.REPLACE) {
            removeSameDish(userId, draftId);
        }
        Map<Long, CartItemRow> inCart = cartItemMapper.findAllByUserId(userId).stream()
                .filter(row -> quantities.containsKey(row.productId()))
                .collect(Collectors.toMap(CartItemRow::productId, Function.identity()));

        quantities.forEach((productId, quantity) -> {
            CartItemRow existing = inCart.get(productId);
            if (existing == null) {
                int stock = cartItemMapper.findStockQuantity(productId)
                        .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));
                requireStock(stock, quantity);
                cartItemMapper.upsert(CartItem.create(userId, productId, quantity));
            } else if (existing.quantity() < quantity) { // 이미 있으면 그 상품까지 포함해 초안 수량을 채운다 (더하지 않는다)
                requireStock(existing.stockQuantity(), quantity);
                cartItemMapper.updateQuantity(existing.cartItemId(), userId, quantity);
            }
        });
        menusOfProduct.forEach((productId, menuIds) -> menuIds.forEach(menuId -> cartItemMapper.insertAiCartMenu(userId, productId, menuId)));
        return cartService.getCart(userId);
    }

    /**
     * 바꾸기: 같은 요리로 담아 둔 상품에서 그 요리 표시를 지우고, 어떤 요리도 쓰지 않게 된 상품은 장바구니에서 뺀다.
     * 다른 요리도 쓰는 상품은 남는다. 이 초안에 다시 담긴 상품은 바로 뒤에 초안 수량으로 새로 담긴다
     */
    private void removeSameDish(Long userId, Long draftId) {
        List<Long> cartItemIds = cartItemMapper.findIdsOfSameDish(userId, draftId);
        if (cartItemIds.isEmpty()) {
            return;
        }
        cartItemMapper.deleteAiCartMenusOfSameDish(userId, draftId);
        cartItemMapper.deleteWithoutAiCartMenu(cartItemIds, userId);
    }

    /** 장바구니 담기와 같은 규칙: 이번에 담을 수량만 재고와 비교한다 */
    private static void requireStock(int stock, int quantity) {
        if (stock < quantity) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }
    }
}
