package com.sonchae.order.service;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.controller.dto.request.OrderListRequest;
import com.sonchae.order.controller.dto.response.InsufficientItem;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.controller.dto.response.OrderSummaryResponse;
import com.sonchae.order.domain.Order;
import com.sonchae.order.domain.OrderItem;
import com.sonchae.order.exception.OrderStockException;
import com.sonchae.order.mapper.OrderMapper;
import com.sonchae.order.mapper.dto.OrderCursor;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.mapper.dto.OrderItemSummaryRow;
import com.sonchae.order.mapper.dto.OrderRow;
import com.sonchae.order.mapper.dto.OrderSummaryRow;
import com.sonchae.order.mapper.dto.OrderTargetRow;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문서. <b>구매 유효성을 검증하고 금액을 확정하는 단계</b>다.
 *
 * <p><b>입력은 상품 목록 + 사용자다.</b> 상품 목록이 어디서 왔는지(장바구니·바로구매·AI 추천)는
 * 주문서가 알지 않는다. 그래서 <b>cart 도메인에 전혀 의존하지 않고</b>, 주문 확정에 필요한
 * 상품 정보를 자기 쿼리(findOrderTargets)로 읽고 재고 판정도 직접 한다.
 *
 * <pre>
 * 장바구니   구매 의도를 관리한다          검증하지 않는다
 * 주문서     구매 유효성을 검증한다        "그 순간에는" 유효했다     ← 여기
 * 결제       실제 거래 정합성을 보장한다    원자적으로 성립했다
 * </pre>
 *
 * <p>재고를 예약하지 않는다. 생성 시 재고 검증은 <b>빠른 실패</b>를 위한 것이고 보장이 아니다 —
 * 조회한 값으로 판정하므로 결제 시점까지 유효함을 보장하지 못한다. 최종 판정은 결제 트랜잭션에서만 한다.
 *
 * <p>이 단계에서 일부러 넣지 않은 것: 조건부 UPDATE · 락 · 멱등키 · 만료 배치.
 * 실험으로 깨뜨려 보고 넣는다.
 *
 * <p>쿠폰은 주문서를 만든 뒤 {@link OrderCouponService} 에서 고른다.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    /**
     * 배송비. 조건이 없어 상수로 둔다 — 무료배송 임계값 같은 조건이 생기면 그때 정책 클래스로 뽑는다
     * (호출부가 주문 생성과 AI 장보기 결제 안내 두 곳이라 뽑는 비용이 거의 없다).
     */
    public static final int SHIPPING_FEE = 3_000;

    private final OrderMapper orderMapper;

    @Transactional
    public OrderResponse create(Long userId, OrderCreateRequest request) {
        List<Long> productIds = request.items().stream().map(OrderItemRequest::productId).toList();
        if (productIds.size() != Set.copyOf(productIds).size()) {
            throw new GeneralException(OrderErrorCode._ORDER_DUPLICATE_ITEM);
        }

        // 주문이 자기 쿼리로 읽는다 (product + product_discount + stock). 장바구니를 거치지 않는다
        Map<Long, OrderTargetRow> targets = orderMapper.findOrderTargets(productIds).stream()
                .collect(Collectors.toMap(OrderTargetRow::productId, row -> row));
        if (targets.size() != productIds.size()) {
            throw new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND);
        }

        // 재고 검증은 빠른 실패용이고 보장이 아니다 — 예약하지 않으므로 결제 시점에 다시 판정한다.
        // 장바구니의 CartItemStockStatus 를 쓰지 않는다: 그 enum 은 LOW_STOCK 임계값(표시용 UX 규칙)을
        // 갖고 있어 참조하면 화면 기준 변경이 주문 판정에 영향을 준다. 주문은 "살 수 있나" 만 본다
        List<InsufficientItem> insufficient = request.items().stream()
                .filter(item -> targets.get(item.productId()).stockQuantity() < item.quantity())
                .map(item -> InsufficientItem.of(targets.get(item.productId()), item.quantity()))
                .toList();
        if (!insufficient.isEmpty()) {
            throw new OrderStockException(insufficient);
        }

        List<OrderItem> items = request.items().stream()
                .map(item -> OrderItem.of(targets.get(item.productId()), item.quantity()))
                .toList();

        int itemsAmount = items.stream().mapToInt(OrderItem::lineAmount).sum();
        Order order = Order.create(userId, itemsAmount, SHIPPING_FEE);
        orderMapper.insert(order);

        items.forEach(item -> item.assignOrderId(order.getId()));
        orderMapper.insertItems(items);
        // AI 장보기에서 만든 주문이면 초안을 남긴다 (결제되면 그 초안이 "결제됨"). 남의 초안 id 는 조용히 무시한다
        if (request.aiCartDraftId() != null) {
            orderMapper.linkAiCartDraft(order.getId(), request.aiCartDraftId(), userId);
        }

        // expires_at·payable 은 DB 가 계산하므로 저장된 행을 다시 읽어 응답한다
        return getOrder(userId, order.getId());
    }

    /**
     * 내 주문 목록 한 페이지. 쿼리 2개로 고정한다 —
     * 주문을 먼저 읽고, 그 id 목록으로 상품을 한 번에 읽어 자바에서 묶는다.
     * 행마다 서브쿼리를 두거나 주문마다 조회하면 페이지 크기만큼 쿼리가 늘어난다.
     */
    @Transactional(readOnly = true)
    public CursorResponse<OrderSummaryResponse> getMyOrders(Long userId, OrderListRequest request) {
        Long cursorId = request.cursor() == null ? null : OrderCursor.decode(request.cursor()).id();

        // hasNext 판정을 위해 한 건 더 읽는다
        List<OrderSummaryRow> rows = orderMapper.findSummariesByUserId(userId, cursorId, request.size() + 1);
        boolean hasNext = rows.size() > request.size();
        List<OrderSummaryRow> page = hasNext ? rows.subList(0, request.size()) : rows;

        if (page.isEmpty()) {
            return CursorResponse.of(List.of(), null);
        }

        Map<Long, List<OrderItemSummaryRow>> itemsByOrderId =
                orderMapper.findItemSummariesByOrderIds(page.stream().map(OrderSummaryRow::orderId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(OrderItemSummaryRow::orderId));

        List<OrderSummaryResponse> content = page.stream()
                .map(order -> OrderSummaryResponse.of(
                        order, itemsByOrderId.getOrDefault(order.orderId(), List.of())))
                .toList();

        String nextCursor = hasNext ? OrderCursor.from(page.getLast()).encode() : null;
        return CursorResponse.of(content, nextCursor);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long userId, Long orderId) {
        OrderRow order = orderMapper.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new GeneralException(OrderErrorCode._ORDER_NOT_FOUND));
        return OrderResponse.of(order, orderMapper.findItemsByOrderId(orderId));
    }

    /**
     * 결제 가능 여부를 판정하고 <b>결제 금액만</b> 돌려준다. 결제 도메인이 호출한다.
     *
     * <p>OrderRow 를 그대로 주지 않는 이유 — 결제가 필요한 것은 금액 하나이고,
     * 주문의 조회 모델을 넘기면 주문 쪽 변경이 결제로 전파된다.
     *
     * <p>금액은 주문서가 확정한 total_amount 다. <b>결제는 재계산하지 않는다.</b>
     * 할인 회차가 그 사이 갈려도 결제 금액은 바뀌지 않는다.
     */
    @Transactional(readOnly = true)
    public int getPayableAmount(Long userId, Long orderId) {
        OrderRow order = orderMapper.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new GeneralException(OrderErrorCode._ORDER_NOT_FOUND));

        if (!order.payable()) {
            throw new GeneralException(PaymentErrorCode._ORDER_NOT_PAYABLE);
        }
        return order.totalAmount();
    }

    /**
     * 주문 행을 잠그고 최신 상태를 돌려준다. 결제 시작·결제 종료·쿠폰 변경이 서로 끼어들지 못하게 한다.
     * 트랜잭션의 첫 조회로 불러야 한다 — 먼저 일반 SELECT 를 하면 그 시점 스냅샷이 잡혀,
     * 락을 기다리는 동안 커밋된 변경을 이후 조회가 보지 못한다.
     *
     * @return 없는 주문이면 null (소유권·존재 검사는 이어지는 조회가 한다)
     */
    @Transactional
    public OrderStatus lockOrder(Long orderId) {
        return orderMapper.findStatusForUpdate(orderId).orElse(null);
    }

    /** 이 주문에 적용한 쿠폰 발급 id (오름차순). 결제가 사용 처리할 대상이다 */
    @Transactional(readOnly = true)
    public List<Long> getCouponHistoryIds(Long orderId) {
        return orderMapper.findCouponHistoryIds(orderId);
    }

    /**
     * 재고 차감 대상. <b>product_id 오름차순으로 정렬해서 돌려준다</b> — 락 획득 순서를 고정해
     * 데드락을 막는다.
     *
     * <p>정렬하지 않으면 주문 A(상품1→2)와 B(상품2→1)가 동시에 재고를 깎을 때
     * 서로 상대가 쥔 행을 기다려 데드락이 난다. UPDATE 가 잡은 행 락은 트랜잭션 끝까지 유지된다.
     * 모든 트랜잭션이 같은 순서로 잡으면 순환 대기가 생기지 않는다.
     */
    @Transactional(readOnly = true)
    public List<OrderItemRow> getItems(Long orderId) {
        return orderMapper.findItemsByOrderId(orderId).stream()
                .sorted(Comparator.comparing(OrderItemRow::productId))
                .toList();
    }

    /**
     * 환불로 인한 취소. 조건부 UPDATE 의 적용 행 수로 이중 환불을 막는다 —
     * 0 행이면 이미 환불됐거나 결제되지 않은 주문이다.
     */
    @Transactional
    public void markCanceledFromPaid(Long userId, Long orderId) {
        if (orderMapper.updateCanceledFromPaid(orderId, userId) == 0) {
            throw new GeneralException(PaymentErrorCode._ORDER_NOT_REFUNDABLE);
        }
    }

    /**
     * 시스템용 취소. 소유권 검사가 없다 — 대사·복구에는 사용자 컨텍스트가 없다.
     * 외부에서 이미 취소된 사실을 우리 쪽에 맞추는 데만 쓴다.
     */
    public void markCanceledFromPaidBySystem(Long orderId) {
        if (orderMapper.updateCanceledFromPaidBySystem(orderId) == 0) {
            throw new GeneralException(PaymentErrorCode._ORDER_NOT_REFUNDABLE);
        }
    }

    /**
     * 주문 한 건. 없거나 남의 주문이면 404 (403 이 아니다 — 존재 자체를 숨긴다).
     * 취소 조율자가 상태를 보고 분기하는 데 쓴다.
     *
     * <p>조건부 UPDATE 에도 user_id 를 함께 걸지만, 그것만으로는 "남의 주문(404)" 과
     * "내 주문이지만 상태가 안 맞음(409)" 을 구분할 수 없어 조회를 한 번 더 한다.
     */
    @Transactional(readOnly = true)
    public OrderRow getOrderRow(Long userId, Long orderId) {
        return orderMapper.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new GeneralException(OrderErrorCode._ORDER_NOT_FOUND));
    }

    /**
     * 결제 확정. 조건부 UPDATE 의 적용 행 수로 이중 결제를 막는다 —
     * 0 행이면 다른 요청이 먼저 결제했거나 취소·만료된 것이다.
     */
    @Transactional
    public void markPaid(Long orderId) {
        if (orderMapper.updatePaid(orderId) == 0) {
            throw new GeneralException(PaymentErrorCode._ORDER_NOT_PAYABLE);
        }
    }

    /**
     * 외부 결제 확정. <b>만료를 보지 않는다</b> — 이미 승인받은 건을 만료로 막으면
     * 돈을 받았는데 주문을 성립시킬 수 없다. 만료는 결제 시도를 만들 때 검사한다.
     *
     * <p>조건부 전이는 그대로다 ({@code status='PENDING'}) — 이중 결제는 여전히 막힌다.
     */
    @Transactional
    public void markPaidFromPg(Long orderId) {
        if (orderMapper.updatePaidFromPg(orderId) == 0) {
            throw new GeneralException(PaymentErrorCode._ORDER_NOT_PAYABLE);
        }
    }

    /**
     * 결제 전 취소. 조건부 UPDATE 로 PENDING 인 주문만 CANCELED 로 바꾼다.
     * 만료된 주문서(expires_at 지남)도 허용한다 — 되돌릴 자원이 없고 목록에서 치우는 행위다.
     *
     * <p>적용 행이 0 이면 이미 취소·결제된 것이다. 동시 취소 요청에서 하나만 성공한다.
     */
    @Transactional
    public void markCanceledFromPending(Long userId, Long orderId) {
        if (orderMapper.updateCanceledFromPending(orderId, userId) == 0) {
            throw new GeneralException(OrderErrorCode._ORDER_NOT_CANCELABLE);
        }
    }

}
