package com.sonchae.cart.mapper;

import com.sonchae.cart.domain.CartItem;
import com.sonchae.cart.mapper.dto.CartAddTarget;
import com.sonchae.cart.mapper.dto.CartItemRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CartItemMapper {

    /** 담기 전 검증용. 상품이 없으면 empty, 아직 안 담은 상품이면 cartQuantity = 0. */
    Optional<CartAddTarget> findAddTarget(@Param("userId") Long userId, @Param("productId") Long productId);

    /** uk_cart_user_product 충돌 시 수량을 더한다 (POST = 누적). */
    int upsert(CartItem cartItem);

    Optional<CartItemRow> findByUserAndProduct(@Param("userId") Long userId, @Param("productId") Long productId);

    List<CartItemRow> findAllByUserId(@Param("userId") Long userId);

    /** 남의 장바구니를 건드리지 못하게 userId 를 조건에 함께 둔다. */
    Optional<CartItemRow> findByIdAndUserId(@Param("cartItemId") Long cartItemId, @Param("userId") Long userId);

    int updateQuantity(@Param("cartItemId") Long cartItemId, @Param("userId") Long userId,
                       @Param("quantity") int quantity);

    int deleteByIdAndUserId(@Param("cartItemId") Long cartItemId, @Param("userId") Long userId);
}
