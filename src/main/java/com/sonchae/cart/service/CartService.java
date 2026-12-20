package com.sonchae.cart.service;

import com.sonchae.cart.controller.dto.request.CartItemAddRequest;
import com.sonchae.cart.controller.dto.request.CartItemQuantityRequest;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.cart.domain.CartItem;
import com.sonchae.cart.mapper.CartItemMapper;
import com.sonchae.cart.mapper.dto.CartItemRow;
import com.sonchae.global.payload.code.error.CartErrorCode;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 장바구니. 재고는 여기서 잡지 않는다 — 담기·수량 변경 시점에는 검증만 하고
 * 실제 차감은 결제 트랜잭션에서 한다. 그래서 담은 뒤 재고가 줄어 결제에서 거절될 수 있고,
 * 그건 의도된 동작이다 (장바구니가 재고를 선점하면 카트에 넣고 안 사는 사람이 재고를 묶는다).
 */
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartItemMapper cartItemMapper;

    /**
     * 담기. 같은 상품이면 행이 늘지 않고 수량이 더해진다.
     * 장바구니 전체를 돌려준다 — 담기 버튼은 장바구니를 띄우지 않은 화면(상품 목록·상세)에 있어서,
     * 헤더 배지(itemCount)를 갱신하려면 집합 수준 값이 필요하다. 항목 하나만 주면 프론트가 GET 을 한 번 더 부른다.
     */
    @Transactional
    public CartResponse add(Long userId, CartItemAddRequest request) {
        int stockQuantity = cartItemMapper.findStockQuantity(request.productId())
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));

        // 이미 담은 수량은 더하지 않고 요청 수량만 검증한다.
        if (stockQuantity < request.quantity()) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }

        cartItemMapper.upsert(CartItem.create(userId, request.productId(), request.quantity()));

        return cart(userId);
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(Long userId) {
        return cart(userId);
    }

    /** 수량 변경 — 증감이 아니라 최종값을 받는다. 담기와 같은 모양으로 장바구니 전체를 돌려준다. */
    @Transactional
    public CartResponse changeQuantity(Long userId, Long cartItemId, CartItemQuantityRequest request) {
        CartItemRow row = cartItemMapper.findByIdAndUserId(cartItemId, userId)
                .orElseThrow(() -> new GeneralException(CartErrorCode._CART_ITEM_NOT_FOUND));

        if (request.quantity() > row.stockQuantity()) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }

        cartItemMapper.updateQuantity(cartItemId, userId, request.quantity());

        return cart(userId);
    }

    /**
     * 결제 완료 후 주문한 항목을 치운다. <b>결제 트랜잭션과 분리된 별도 트랜잭션에서 호출된다</b> —
     * 장바구니 정리는 거래의 구성 요소가 아니라 사용자 편의이고, 실패해도 결제는 유효하다.
     *
     * <p>어느 항목을 치울지는 결제 요청이 알려준다. 주문 상품(product_id)으로 추측하면
     * 바로구매한 상품이 우연히 장바구니에 있을 때 의도치 않게 지워진다.
     *
     * @return 지워진 행 수
     */
    @Transactional
    public int removeOrdered(Long userId, List<Long> cartItemIds) {
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            return 0;
        }
        return cartItemMapper.deleteByIdsAndUserId(cartItemIds, userId);
    }

    @Transactional
    public void remove(Long userId, Long cartItemId) {
        if (cartItemMapper.deleteByIdAndUserId(cartItemId, userId) == 0) {
            throw new GeneralException(CartErrorCode._CART_ITEM_NOT_FOUND);
        }
    }

    /** 장바구니 전체 (상품마다 담아 준 AI 장보기 요리 포함). AI 장보기 담기도 이걸로 돌려준다 */
    CartResponse cart(Long userId) {
        return CartResponse.of(cartItemMapper.findAllByUserId(userId), cartItemMapper.findAiCartMenusByUserId(userId));
    }
}
