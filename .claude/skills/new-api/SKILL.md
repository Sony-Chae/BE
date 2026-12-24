---
name: new-api
description: SonChae 에 새 REST API(엔드포인트, 컨트롤러, Specification, 서비스, DTO, 에러 코드)를 추가하거나 기존 API 를 컨벤션에 맞게 고칠 때 사용한다.
---

# 새 API 추가 절차

CLAUDE.md 와 `.claude/rules/api-controller.md` 의 컨벤션을 따른다. 아래 순서대로 만들고, 마지막에 체크리스트로 검증한다.

## 1. URI · 상태 코드 먼저 정하기

작성 전에 사용자에게 한 줄로 보여준다: `POST /api/orders → 201, body OrderResponse`.
URI 는 복수형 명사, 상태 코드는 `.claude/rules/api-controller.md` 의 표를 따른다.

## 2. 파일 템플릿 (예: order 도메인)

### Specification — `order/controller/specification/OrderSpecification.java`

```java
@Tag(name = "주문", description = "주문 생성·조회·취소")
public interface OrderSpecification {

    @Operation(summary = "주문 생성", description = "장바구니 상품으로 주문을 생성합니다.\n\n- 재고가 부족하면 409")
    @ApiResponse(responseCode = "201", description = "생성 성공")
    @ApiResponse(responseCode = "400", description = "요청 값 오류",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "재고 부족 (ORDER409-OUT_OF_STOCK)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<OrderResponse> createOrder(@Parameter(hidden = true) Long userId, OrderCreateRequest request);

    @Operation(summary = "주문 취소")
    @ApiResponse(responseCode = "204", description = "취소 성공")
    @ApiResponse(responseCode = "404", description = "존재하지 않는 주문 (ORDER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> cancelOrder(@Parameter(hidden = true) Long userId,
                                     @Parameter(description = "주문 id", example = "1") Long orderId);
}
```

### Controller — Swagger 어노테이션 없음, 로직 없음

```java
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController implements OrderSpecification {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@LoginUser Long userId,
                                                     @Valid @RequestBody OrderCreateRequest request) {
        OrderResponse response = orderService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<Void> cancelOrder(@LoginUser Long userId, @PathVariable Long orderId) {
        orderService.cancel(userId, orderId);
        return ResponseEntity.noContent().build();
    }
}
```

### DTO — record + 정적 팩토리

```java
@Schema(description = "주문")
public record OrderResponse(
        @Schema(example = "1") Long orderId,
        @Schema(example = "29400") int totalPrice
) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getTotalPrice());
    }
}

public record OrderCreateRequest(
        @NotEmpty(message = "주문 상품은 1개 이상이어야 합니다.") List<@Valid OrderItemRequest> items
) {}
```

### Domain — 생성은 의미 있는 정적 팩토리로

```java
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Order {
    ...
    public static Order create(Long userId, int totalPrice) {
        return Order.builder().userId(userId).totalPrice(totalPrice).status(OrderStatus.CREATED).build();
    }
}
```

### Service — `new`/`builder()` 대신 팩토리 호출, 실패는 GeneralException

```java
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;

    @Transactional
    public OrderResponse create(Long userId, OrderCreateRequest request) {
        Order order = Order.create(userId, calculateTotal(request));
        orderMapper.insert(order);
        return OrderResponse.from(order);
    }

    @Transactional
    public void cancel(Long userId, Long orderId) {
        Order order = orderMapper.findById(orderId)
                .filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> new GeneralException(OrderErrorCode._ORDER_NOT_FOUND));
        ...
    }
}
```

### ErrorCode — `global/payload/code/error/OrderErrorCode.java`

```java
@Getter
@AllArgsConstructor
public enum OrderErrorCode implements BaseCode {
    _ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "ORDER404-NOT_FOUND", "존재하지 않는 주문입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
```

## 3. 마무리

- `SecurityConfig` 에서 인증이 필요한지/공개인지 확인한다.
- `docs/development.md` 의 API 표에 한 줄 추가한다 (🔒 = 인증 필요).
- `./gradlew compileJava` 로 컴파일을 확인한다.

## 체크리스트

- [ ] 컨트롤러에 `io.swagger` import 가 없다
- [ ] Specification 에 모든 성공·실패 `@ApiResponse` 와 에러 코드가 있다
- [ ] 반환 타입이 `ResponseEntity<T>`, 상태 코드가 `api-controller.md` 표와 맞다 (생성 201+DTO·Location 없음, 수정 200+DTO, 삭제 204)
- [ ] URI 에 동사가 없다 (CRUD 로 표현 안 되는 행위 제외)
- [ ] 서비스에서 DTO/도메인을 `new`·`builder()` 로 직접 만들지 않는다
- [ ] 실패는 `GeneralException(ErrorCode)` 로만 던진다
