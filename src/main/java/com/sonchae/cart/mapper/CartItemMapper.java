package com.sonchae.cart.mapper;

import com.sonchae.cart.domain.CartItem;
import com.sonchae.cart.mapper.dto.CartItemAiMenuRow;
import com.sonchae.cart.mapper.dto.CartItemAllergyRow;
import com.sonchae.cart.mapper.dto.CartItemRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CartItemMapper {

    /** 담기 전 검증용. 상품(=stock 행)이 없으면 empty. 이미 담은 수량은 보지 않는다. */
    Optional<Integer> findStockQuantity(@Param("productId") Long productId);

    /** uk_cart_user_product 충돌 시 수량을 더한다 (POST = 누적). */
    int upsert(CartItem cartItem);

    Optional<CartItemRow> findByUserAndProduct(@Param("userId") Long userId, @Param("productId") Long productId);

    List<CartItemRow> findAllByUserId(@Param("userId") Long userId);

    /**
     * 주문서 생성 시 선택한 항목만 읽는다. userId 를 함께 걸어 남의 항목이 섞이면 결과에서 빠진다
     * (호출부가 요청 개수와 결과 개수를 비교해 거절한다).
     */
    List<CartItemRow> findByIdsAndUserId(@Param("cartItemIds") List<Long> cartItemIds,
                                         @Param("userId") Long userId);

    /** 남의 장바구니를 건드리지 못하게 userId 를 조건에 함께 둔다. */
    Optional<CartItemRow> findByIdAndUserId(@Param("cartItemId") Long cartItemId, @Param("userId") Long userId);

    /** AI 장보기 담기: (userId, productId) 행을 그 요리도 쓴다고 남긴다. 이미 있으면 그대로 */
    int insertAiCartMenu(@Param("userId") Long userId, @Param("productId") Long productId,
                         @Param("draftMenuId") Long draftMenuId);

    /**
     * 내 장바구니에서 이 초안과 같은 요리 (menu_key) 로 AI 장보기가 담아 둔 상품 행. 이 초안이 전에 담은 것과
     * 다른 초안이 같은 요리로 담은 것 모두
     */
    List<Long> findIdsOfSameDish(@Param("userId") Long userId, @Param("draftId") Long draftId);

    /** 그 행들에서 같은 요리 표시를 지운다 (다른 요리 표시는 남는다) */
    int deleteAiCartMenusOfSameDish(@Param("userId") Long userId, @Param("draftId") Long draftId);

    /** 그 행들 중 이제 어떤 요리도 쓰지 않는 행을 장바구니에서 뺀다 */
    int deleteWithoutAiCartMenu(@Param("cartItemIds") List<Long> cartItemIds, @Param("userId") Long userId);

    /** 장바구니 알레르기 검사 재료 (상품 이름·알레르기 표시·원재료). 장바구니 순서 */
    List<CartItemAllergyRow> findAllergyInfoByUserId(@Param("userId") Long userId);

    /** 내 장바구니 상품마다 담아 준 AI 장보기 요리 (직접 담은 상품은 없음) */
    List<CartItemAiMenuRow> findAiCartMenusByUserId(@Param("userId") Long userId);

    int updateQuantity(@Param("cartItemId") Long cartItemId, @Param("userId") Long userId,
                       @Param("quantity") int quantity);

    int deleteByIdAndUserId(@Param("cartItemId") Long cartItemId, @Param("userId") Long userId);

    /** 결제 완료 후 정리. userId 를 함께 걸어 남의 장바구니는 지워지지 않는다. */
    int deleteByIdsAndUserId(@Param("cartItemIds") List<Long> cartItemIds, @Param("userId") Long userId);

    /** 회원 탈퇴 시 전부 삭제. */
    int deleteByUserId(@Param("userId") Long userId);
}
