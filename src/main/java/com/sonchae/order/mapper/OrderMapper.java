package com.sonchae.order.mapper;

import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.domain.Order;
import com.sonchae.order.domain.OrderItem;
import com.sonchae.order.mapper.dto.OrderCouponTargetRow;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.mapper.dto.OrderItemSummaryRow;
import com.sonchae.order.mapper.dto.OrderRow;
import com.sonchae.order.mapper.dto.OrderSummaryRow;
import com.sonchae.order.mapper.dto.OrderTargetRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OrderMapper {

    /**
     * 주문서 확정에 필요한 상품 정보를 주문이 직접 읽는다 (product + product_discount + stock).
     * 장바구니를 거치지 않으므로 상품 목록이 어디서 왔는지와 무관하다.
     * 없는 상품은 결과에서 빠지므로 호출부가 요청 개수와 비교해 거절한다.
     */
    List<OrderTargetRow> findOrderTargets(@Param("productIds") List<Long> productIds);

    /** expires_at 은 DB 가 NOW() 기준으로 계산한다. 생성된 id 는 order.id 에 채워진다. */
    int insert(Order order);

    int insertItems(@Param("items") List<OrderItem> items);

    /** 주문에 AI 장바구니 초안을 남긴다. 그 회원의 초안일 때만 (아니면 0) */
    int linkAiCartDraft(@Param("orderId") Long orderId, @Param("draftId") Long draftId, @Param("userId") Long userId);

    /** 남의 주문을 읽지 못하게 userId 를 조건에 함께 둔다. */
    Optional<OrderRow> findByIdAndUserId(@Param("orderId") Long orderId, @Param("userId") Long userId);

    List<OrderItemRow> findItemsByOrderId(@Param("orderId") Long orderId);

    // ---------- 쿠폰 ----------

    List<OrderCouponTargetRow> findCouponTargets(@Param("orderId") Long orderId);

    /** 이 주문에 적용한 쿠폰 발급 id (오름차순) */
    List<Long> findCouponHistoryIds(@Param("orderId") Long orderId);

    /** 주문 행을 잠그고 최신 상태를 읽는다 */
    Optional<OrderStatus> findStatusForUpdate(@Param("orderId") Long orderId);

    /** 시작만 하고 끝나지 않은 결제 시도가 있는가 */
    boolean existsReadyPayment(@Param("orderId") Long orderId);

    int clearItemCoupons(@Param("orderId") Long orderId);

    int updateItemCoupon(@Param("orderId") Long orderId, @Param("productId") Long productId,
                         @Param("couponHistoryId") Long couponHistoryId, @Param("discountAmount") int discountAmount);

    /** 쿠폰 할인 합계를 저장하고 결제 금액을 다시 계산한다 */
    int updateDiscount(@Param("orderId") Long orderId, @Param("discountAmount") int discountAmount);

    /**
     * 내 주문 목록 한 페이지. 최신순(id DESC)이고 cursorId 가 있으면 그보다 작은 id 만 읽는다.
     * hasNext 판정을 위해 호출부가 size + 1 을 limit 으로 넘긴다.
     */
    List<OrderSummaryRow> findSummariesByUserId(@Param("userId") Long userId,
                                                @Param("cursorId") Long cursorId,
                                                @Param("limit") int limit);

    /** 목록의 대표 상품·항목 수를 만들기 위한 조회. 주문마다 쿼리를 돌리지 않게 id 목록으로 한 번에 읽는다. */
    List<OrderItemSummaryRow> findItemSummariesByOrderIds(@Param("orderIds") List<Long> orderIds);

    /**
     * 결제 전 취소. PENDING 인 주문만 CANCELED 로 바꾼다.
     *
     * @return 적용 행 수. 0 이면 이미 취소·결제됐거나 남의 주문이다
     */
    int updateCanceledFromPending(@Param("orderId") Long orderId, @Param("userId") Long userId);

    /**
     * 환불로 인한 취소. <b>PAID 인 주문만</b> CANCELED 로 바꾼다.
     *
     * @return 적용 행 수. 0 이면 이미 환불됐거나 결제되지 않은 것이다 — 이중 환불을 여기서 막는다
     */
    int updateCanceledFromPaid(@Param("orderId") Long orderId, @Param("userId") Long userId);

    /**
     * 시스템용 취소. 소유권 조건이 없다 — 대사 배치에는 사용자 컨텍스트가 없다.
     *
     * @return 적용 행 수. 0 이면 이미 취소됐거나 결제 상태가 아니다
     */
    int updateCanceledFromPaidBySystem(@Param("orderId") Long orderId);

    /**
     * 결제 확정. PENDING 이고 만료되지 않은 주문만 PAID 로 바꾼다.
     *
     * @return 적용 행 수. 0 이면 이미 결제·취소됐거나 만료된 것이다 — 이중 결제를 여기서 막는다
     */
    /**
     * 외부 결제 확정. <b>만료 조건이 없다</b> — 이미 승인받은 건을 만료로 막으면
     * 돈을 받았는데 주문을 성립시킬 수 없다. 만료는 시작 시점에만 검사한다.
     */
    int updatePaidFromPg(@Param("orderId") Long orderId);

    int updatePaid(@Param("orderId") Long orderId);
}
