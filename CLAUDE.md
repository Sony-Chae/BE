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

## DB 스키마 (Flyway)

- 스키마 변경은 `src/main/resources/db/migration/V{yyyyMMddHHmm}__{설명}.sql` **새 파일**로 추가한다 (예: `V202612061530__add_order_memo.sql`). 버전은 작성 시각.
- 이미 있는 `V*.sql` 은 수정하지 않는다 (체크섬 불일치로 기존 DB 에서 기동 실패). 파일 하나에 변경 하나.
- 되돌릴 실험용 변경은 `docker/mysql/experiment/` 에 둔다.

## Controller · 응답 상태 코드

컨트롤러 작성 규칙과 상태 코드 표는 `.claude/rules/api-controller.md` 에 있다 (컨트롤러 파일을 다룰 때 자동 로드).

## 에러 처리

- 실패 응답은 컨트롤러에서 직접 만들지 않는다. 서비스에서 `throw new GeneralException({Domain}ErrorCode.XXX)` → `ExceptionAdvice` 가 `ReasonDTO` 로 변환한다.
- 에러 코드는 `global/payload/code/error/{Domain}ErrorCode` enum (`implements BaseCode`), 코드 형식 `{DOMAIN}{STATUS}-{REASON}` (예: `PRODUCT404-NOT_FOUND`).

## RESTful URI

- `/api/{복수형 명사}` + `/{id}` (`/api/products/{productId}`). 동사 금지 (`/getProduct`, `/createOrder` ✗).
- 계층 관계는 하위 리소스로: `/api/products/{productId}/reviews`.
- 내 리소스는 `/me`: `/api/users/me`, `/api/users/me/orders`.
- CRUD 로 표현이 안 되는 행위만 동사형 하위 경로 허용 (`/api/auth/reissue`, `/api/orders/{orderId}/cancel`) 이고 POST.
- 경로는 kebab-case, 쿼리 파라미터·JSON 필드는 camelCase. 경로 변수는 `{도메인}Id`.
- 필터·정렬·페이징은 쿼리 파라미터 (`?categoryId=&sort=&cursor=&size=`), 요청 DTO 는 `@ParameterObject @Valid @ModelAttribute`.

## Service · DTO 변환 (정적 팩토리 메서드)

- 서비스에서 DTO·도메인 객체를 만들 때 `new` 나 `builder()` 를 직접 쓰지 않고 **해당 클래스의 정적 팩토리 메서드**를 호출한다.
  - 하나에서 변환: `from(source)` — `UserResponse.from(user)`, 스트림은 `.map(ProductSummaryResponse::from)`
  - 여러 값 조합: `of(a, b, ...)` — `CursorResponse.of(content, nextCursor)`
  - 의미 있는 생성: 의도가 드러나는 이름 — `User.createKakaoUser(kakaoUser)`, `Order.create(userId, items)`
  - 요청 DTO → 도메인/조건 객체 변환은 요청 DTO 의 `toXxx()` 또는 대상의 `from(request)`.
- 응답 DTO 는 `controller/dto/response` 의 record 이고 `@Schema(description, example)` 로 문서화한다.
- 조회 전용 서비스/메서드는 `@Transactional(readOnly = true)`. 외부 API 호출은 트랜잭션 밖에서 한다.
- 없는 리소스는 `Optional.orElseThrow(() -> new GeneralException(...))`.
