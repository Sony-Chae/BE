---
paths:
  - "src/main/java/**/controller/**/*.java"
---

# Controller · REST API 응답 컨벤션

모든 API 는 프론트엔드(Vue/Axios)와의 통신 일관성을 위해 **예외 없이 명확한 상태 코드와 JSON 본문(또는 204)** 규칙을 따른다.

## 1. HTTP 상태 코드 및 반환 형태

| 상황 | 상태 코드 | 컨트롤러 반환 |
|---|---|---|
| 조회 (`GET`) | 200 | `ResponseEntity.ok(response)` |
| 생성 (`POST`) | 201 + 생성된 리소스 DTO | `ResponseEntity.status(HttpStatus.CREATED).body(response)` |
| 수정 (`PUT`, `PATCH`) | 200 + 수정된 최신 리소스 DTO | `ResponseEntity.ok(response)` |
| 삭제 (`DELETE`) | 204 | `ResponseEntity.noContent().build()` |
| 행위/처리 결과를 돌려주는 POST (로그인, 재발급 등) | 200 | `ResponseEntity.ok(response)` |
| 돌려줄 데이터가 전혀 없는 행위 (로그아웃, 읽음 처리 같은 단순 상태 토글) | 204 | `ResponseEntity.noContent().build()` |

- 생성 시 `ResponseEntity.created(URI)` 로 `Location` 헤더를 조립하지 않는다.
- 수정 후에는 프론트엔드가 별도 `GET` 재호출 없이 화면을 갱신할 수 있도록 최신 데이터를 반환한다. 204 는 위 표의 예외 경우에만 쓴다.
- 성공 응답은 DTO 를 래퍼 없이 그대로 body 에 담는다.
- 목록은 무한스크롤 커서 방식으로 `CursorResponse<T>` (`content`, `nextCursor`, `hasNext`) 를 반환한다. offset(`page`) 페이징은 쓰지 않는다.
  - 요청은 `cursor`(직전 응답의 `nextCursor`, 첫 페이지는 비움) + `size`. 커서는 (정렬 키, id) 를 Base64URL 로 감싼 불투명 문자열이고, 형식 오류·정렬 불일치는 서비스에서 `{DOMAIN}400-INVALID_CURSOR` 로 던진다.
  - `size + 1` 건을 조회해 `hasNext` 를 판단한다. 목록 API 에서 COUNT 를 돌리지 않는다.
  - 총 개수가 필요하면 같은 필터를 받는 `GET /api/{복수형}/count` → 200 `{ totalCount }` 를 따로 둔다 (필터가 바뀔 때만 호출). 목록·count 는 매퍼의 같은 필터 `<sql>` 조각을 공유한다.
  - 정렬마다 id 를 보조 정렬로 붙이고, keyset 조건은 ORDER BY 와 같은 순서로 비교한다. 예시: `ProductCursor`, `ProductMapper.xml`.
- 실패 응답은 컨트롤러에서 만들지 않는다 (서비스의 `GeneralException` → `ExceptionAdvice` → `ReasonDTO`).

## 2. DTO

- 컨트롤러 요청/응답 객체는 Java `record` 로 작성한다 (`*Request`, `*Response`).
- 컨트롤러에서 엔티티나 MyBatis Row DTO 를 직접 반환하지 않고, 반드시 응답 `record` 로 변환해서 반환한다.

## 3. Controller · Specification 분리

- **Swagger 어노테이션은 `{Domain}Specification` 인터페이스에만** 둔다. 컨트롤러는 `implements {Domain}Specification` 하고 `@Operation`, `@ApiResponse`, `@Tag`, `@Parameter(description=...)` 를 직접 붙이지 않는다.
  - Specification 에는 `@Tag`, 메서드별 `@Operation(summary, description)`, 성공·실패 `@ApiResponse` 를 모두 적는다.
  - 실패 응답은 `content = @Content(schema = @Schema(implementation = ReasonDTO.class))` 와 에러 코드(`USER404-NOT_FOUND` 등)를 description 에 명시한다.
  - Swagger 에 노출하지 않을 파라미터(쿠키, `@LoginUser`)는 Specification 쪽에서 `@Parameter(hidden = true)`.
- Spring MVC 어노테이션(`@GetMapping`, `@RequestBody`, `@Valid`, `@PathVariable`, `@LoginUser` 등)은 컨트롤러에 둔다.
- 컨트롤러에는 비즈니스 로직을 두지 않는다. 서비스 호출 → `ResponseEntity` 로 감싸서 반환만 한다.
- 반환 타입은 항상 `ResponseEntity<T>`.

## 구현 예시

```java
@PostMapping("/items")
public ResponseEntity<CartItemResponse> addCartItem(@LoginUser Long userId,
                                                    @Valid @RequestBody CartItemAddRequest request) {
    CartItemResponse response = cartService.add(userId, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}

@PatchMapping("/items/{cartItemId}")
public ResponseEntity<CartItemResponse> updateCartItem(@LoginUser Long userId,
                                                       @PathVariable Long cartItemId,
                                                       @Valid @RequestBody CartItemUpdateRequest request) {
    return ResponseEntity.ok(cartService.update(userId, cartItemId, request));
}

@DeleteMapping("/items/{cartItemId}")
public ResponseEntity<Void> deleteCartItem(@LoginUser Long userId,
                                           @PathVariable Long cartItemId) {
    cartService.delete(userId, cartItemId);
    return ResponseEntity.noContent().build();
}
```
