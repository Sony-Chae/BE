# SonChae BE 코드 컨벤션

Spring Boot 4.1 · Java 21 · MyBatis · Spring Security + JWT · springdoc. 새 API 를 만들 때는 `/new-api` 스킬의 템플릿을 따른다.

## 패키지 구조 (도메인별)

```
com.sonchae.{domain}
├── controller/
│   ├── {Domain}Controller.java
│   ├── specification/{Domain}Specification.java   # Swagger 문서 전용 인터페이스
│   └── dto/request|response/
├── service/
├── mapper/ (+ mapper/dto/  : DB 조회용 Row, 검색 조건)
├── domain/
└── constants/                                     # enum
```

## Controller

- **Swagger 어노테이션은 `{Domain}Specification` 인터페이스에만** 둔다. 컨트롤러는 `implements {Domain}Specification` 하고 `@Operation`, `@ApiResponse`, `@Tag`, `@Parameter(description=...)` 를 직접 붙이지 않는다.
  - Specification 에는 `@Tag`, 메서드별 `@Operation(summary, description)`, 성공·실패 `@ApiResponse` 를 모두 적는다.
  - 실패 응답은 `content = @Content(schema = @Schema(implementation = ReasonDTO.class))` 와 에러 코드(`USER404-NOT_FOUND` 등)를 description 에 명시한다.
  - Swagger 에 노출하지 않을 파라미터(쿠키, `@LoginUser`)는 Specification 쪽에서 `@Parameter(hidden = true)`.
- Spring MVC 어노테이션(`@GetMapping`, `@RequestBody`, `@Valid`, `@PathVariable`, `@LoginUser` 등)은 컨트롤러에 둔다.
- 컨트롤러에는 비즈니스 로직을 두지 않는다. 서비스 호출 → `ResponseEntity` 로 감싸서 반환만 한다.
- 반환 타입은 항상 `ResponseEntity<T>`.

## 응답 형식

- **성공**: 응답 DTO(record)를 래퍼 없이 그대로 body 에 담는다. 목록 페이징은 `PageResponse<T>`.
- **실패**: 컨트롤러에서 직접 만들지 않는다. 서비스에서 `throw new GeneralException({Domain}ErrorCode.XXX)` → `ExceptionAdvice` 가 `ReasonDTO` 로 변환한다.
- 에러 코드는 `global/payload/code/error/{Domain}ErrorCode` enum (`implements BaseCode`), 코드 형식 `{DOMAIN}{STATUS}-{REASON}` (예: `PRODUCT404-NOT_FOUND`).

| 상황 | 상태 코드 | 컨트롤러 반환 |
|---|---|---|
| 조회 (GET) | 200 | `ResponseEntity.ok(body)` |
| 리소스 생성 (POST) | 201 + `Location` | `ResponseEntity.created(uri).body(body)` (body 없으면 `.build()`) |
| 행위/처리 결과를 돌려주는 POST (로그인, 재발급 등) | 200 | `ResponseEntity.ok(body)` |
| 돌려줄 body 가 없는 POST·PUT·PATCH·DELETE | 204 | `ResponseEntity.noContent().build()` |
| 수정 후 변경된 리소스를 돌려줄 때 (PUT/PATCH) | 200 | `ResponseEntity.ok(body)` |

## RESTful URI

- `/api/{복수형 명사}` + `/{id}` (`/api/products/{productId}`). 동사 금지 (`/getProduct`, `/createOrder` ✗).
- 계층 관계는 하위 리소스로: `/api/products/{productId}/reviews`.
- 내 리소스는 `/me`: `/api/users/me`, `/api/users/me/orders`.
- CRUD 로 표현이 안 되는 행위만 동사형 하위 경로 허용 (`/api/auth/reissue`, `/api/orders/{orderId}/cancel`) 이고 POST.
- 경로는 kebab-case, 쿼리 파라미터·JSON 필드는 camelCase. 경로 변수는 `{도메인}Id`.
- 필터·정렬·페이징은 쿼리 파라미터 (`?categoryId=&sort=&page=&size=`), 요청 DTO 는 `@ParameterObject @Valid @ModelAttribute`.

## Service · DTO 변환 (정적 팩토리 메서드)

- 서비스에서 DTO·도메인 객체를 만들 때 `new` 나 `builder()` 를 직접 쓰지 않고 **해당 클래스의 정적 팩토리 메서드**를 호출한다.
  - 하나에서 변환: `from(source)` — `UserResponse.from(user)`, 스트림은 `.map(ProductSummaryResponse::from)`
  - 여러 값 조합: `of(a, b, ...)` — `PageResponse.of(content, page, size, total)`
  - 의미 있는 생성: 의도가 드러나는 이름 — `User.createKakaoUser(kakaoUser)`, `Order.create(userId, items)`
  - 요청 DTO → 도메인/조건 객체 변환은 요청 DTO 의 `toXxx()` 또는 대상의 `from(request)`.
- 응답 DTO 는 `controller/dto/response` 의 record 이고 `@Schema(description, example)` 로 문서화한다.
- 조회 전용 서비스/메서드는 `@Transactional(readOnly = true)`. 외부 API 호출은 트랜잭션 밖에서 한다.
- 없는 리소스는 `Optional.orElseThrow(() -> new GeneralException(...))`.
