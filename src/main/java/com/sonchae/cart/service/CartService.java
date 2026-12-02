package com.sonchae.cart.service;

import com.sonchae.cart.controller.dto.request.CartItemAddRequest;
import com.sonchae.cart.controller.dto.request.CartItemQuantityRequest;
import com.sonchae.cart.controller.dto.response.CartItemResponse;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.cart.domain.CartItem;
import com.sonchae.cart.mapper.CartItemMapper;
import com.sonchae.cart.mapper.dto.CartAddTarget;
import com.sonchae.cart.mapper.dto.CartItemRow;
import com.sonchae.global.payload.code.error.CartErrorCode;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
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

    /** 담기. 같은 상품이면 행이 늘지 않고 수량이 더해진다. */
    @Transactional
    public CartItemResponse add(Long userId, CartItemAddRequest request) {
        CartAddTarget target = cartItemMapper.findAddTarget(userId, request.productId())
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));

        if (!target.canAdd(request.quantity())) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }

        cartItemMapper.upsert(CartItem.create(userId, request.productId(), request.quantity()));

        return cartItemMapper.findByUserAndProduct(userId, request.productId())
                .map(CartItemResponse::from)
                .orElseThrow(() -> new GeneralException(CartErrorCode._CART_ITEM_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(Long userId) {
        return CartResponse.from(cartItemMapper.findAllByUserId(userId));
    }

    /** 수량 변경 — 증감이 아니라 최종값을 받는다. */
    @Transactional
    public CartItemResponse changeQuantity(Long userId, Long cartItemId, CartItemQuantityRequest request) {
        CartItemRow row = cartItemMapper.findByIdAndUserId(cartItemId, userId)
                .orElseThrow(() -> new GeneralException(CartErrorCode._CART_ITEM_NOT_FOUND));

        if (request.quantity() > row.stockQuantity()) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }

        cartItemMapper.updateQuantity(cartItemId, userId, request.quantity());

        return cartItemMapper.findByIdAndUserId(cartItemId, userId)
                .map(CartItemResponse::from)
                .orElseThrow(() -> new GeneralException(CartErrorCode._CART_ITEM_NOT_FOUND));
    }

    @Transactional
    public void remove(Long userId, Long cartItemId) {
        if (cartItemMapper.deleteByIdAndUserId(cartItemId, userId) == 0) {
            throw new GeneralException(CartErrorCode._CART_ITEM_NOT_FOUND);
        }
    }
}
