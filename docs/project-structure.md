# 프로젝트 구조

Spring Boot 4.1 · Java 21 · MyBatis · MySQL 8.4 · Redis 7.4 · springdoc(Swagger)

## 디렉터리

```
SonChae/
├─ docker-compose.yml          MySQL, Redis 컨테이너
├─ docker/mysql/init/          DB 최초 생성 시 자동 실행되는 SQL (파일명 순서대로)
│   ├─ 01_schema.sql           coupon, coupon_history
│   ├─ 02_category.sql         category + 대분류/소분류 시드 데이터
│   └─ 03_product.sql          product (category FK 때문에 category 보다 뒤)
├─ k6/                         부하 테스트 스크립트
├─ docs/                       팀 문서 (이 파일, git-convention.md)
├─ .github/                    이슈·PR 템플릿
├─ .env.example                환경 변수 목록 (복사해서 .env 로 사용)
└─ src/main/
    ├─ java/com/sonchae/
    │   ├─ global/             여러 도메인이 함께 쓰는 코드
    │   ├─ category/           카테고리 도메인
    │   ├─ product/            상품 도메인
    │   └─ coupon/             쿠폰 도메인
    └─ resources/
        ├─ application.yml
        └─ mapper/             MyBatis SQL (XxxMapper.xml)
```

## 도메인 패키지 구조

도메인마다 같은 구조를 씁니다. `product` 기준입니다.

```
product/
├─ controller/
│   ├─ ProductController.java              요청 매핑·바인딩만 (implements ProductSpecification)
│   ├─ specification/
│   │   └─ ProductSpecification.java       Swagger 문서 (@Tag, @Operation, @ApiResponse)
│   └─ dto/
│       ├─ request/ProductSearchRequest    요청 DTO (+ @Valid 검증 어노테이션)
│       └─ response/ProductSummaryResponse 응답 DTO
├─ service/ProductService.java             비즈니스 로직, 트랜잭션
├─ mapper/
│   ├─ ProductMapper.java                  MyBatis 인터페이스 (@Mapper)
│   └─ dto/ProductSummaryRow ...           SQL 조회 결과를 담는 객체, Mapper 에 넘기는 조건 객체
├─ domain/Product.java                     테이블과 1:1 로 대응하는 객체
├─ constants/ProductSort.java              enum 상수
└─ importer/                               외부 API 데이터 적재 (product 전용, 아래 참고)
```

```
요청 → Controller → Service → Mapper(인터페이스) → resources/mapper/ProductMapper.xml(SQL) → DB
```

| 위치 | 규칙 |
|---|---|
| `controller` | 요청을 받아 Service 를 호출하고 `ResponseEntity` 로 감싸 반환만 합니다. 로직을 넣지 않습니다. |
| `controller/specification` | Swagger 어노테이션은 **여기에만** 둡니다. Controller 에는 `@GetMapping`, `@Valid`, `@PathVariable` 같은 동작 어노테이션만 남깁니다. |
| `controller/dto/request`, `response` | 요청·응답 DTO 는 `record` 로 만듭니다. 응답 DTO 는 `from(...)` 정적 메서드로 변환합니다. |
| `service` | 조회는 `@Transactional(readOnly = true)`. 예외는 `GeneralException` 으로 던집니다. |
| `mapper` | 인터페이스에 `@Mapper` 를 붙이면 `MyBatisConfig` 가 자동으로 스캔합니다. 단건 조회는 `Optional` 로 반환합니다. |
| `mapper/dto` | JOIN 결과처럼 테이블과 모양이 다른 조회 결과는 `XxxRow`, Mapper 에 넘기는 조건은 `XxxCondition` 으로 둡니다. |
| `resources/mapper/*.xml` | `namespace` 는 Mapper 인터페이스의 전체 이름. `map-underscore-to-camel-case` 가 켜져 있어 `stock_quantity` → `stockQuantity` 로 자동 매핑됩니다. |

### 새 도메인을 추가할 때

1. `docker/mysql/init/` 에 `0N_xxx.sql` 추가 (FK 가 있으면 참조하는 테이블보다 뒤 번호)
2. `xxx/domain`, `xxx/mapper/XxxMapper.java`, `resources/mapper/XxxMapper.xml`
3. `xxx/service`
4. `xxx/controller` + `specification` + `dto/request`, `dto/response`
5. 에러 코드가 필요하면 `global/payload/code/error/XxxErrorCode.java`

## global 패키지

```
global/
├─ config/
│   ├─ MyBatisConfig.java       @Mapper 인터페이스 스캔
│   ├─ RedisConfig.java         StringRedisTemplate
│   └─ OpenApiConfig.java       Swagger 기본 정보
├─ common/
│   └─ PageResponse.java        페이지 응답 공통 형식
└─ payload/
    ├─ code/
    │   ├─ BaseCode.java        에러 코드 인터페이스 (httpStatus, code, message)
    │   ├─ ReasonDTO.java       에러 응답 body
    │   └─ error/               도메인별 에러 코드 enum (CommonErrorCode, ProductErrorCode ...)
    └─ exception/
        ├─ GeneralException.java
        └─ ExceptionAdvice.java 예외 → HTTP 상태 + ReasonDTO 로 변환
```

## 응답 형식

**성공**: DTO 를 그대로 반환합니다. 별도 래퍼(`success`, `data` 등)로 감싸지 않습니다.

```java
return ResponseEntity.ok(productService.getProduct(productId));
```

**실패**: Service 에서 에러 코드로 예외를 던지면 `ExceptionAdvice` 가 응답을 만듭니다.

```java
throw new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND);
```

```json
// 404
{ "httpStatus": "404 NOT_FOUND", "code": "PRODUCT404-NOT_FOUND", "message": "존재하지 않는 상품입니다." }
```

에러 코드는 `{도메인}{HTTP상태}-{이유}` 형식입니다. (예: `PRODUCT404-NOT_FOUND`, `COUPON409-SOLD_OUT`)

`ExceptionAdvice` 가 함께 처리하는 것

| 상황 | 응답 |
|---|---|
| `@Valid` 검증 실패, 타입 불일치(`/api/products/abc`) | 400 `COMMON400` + 원인 메시지 |
| DB 제약조건 위반(중복 키 등) | 409 `COMMON409` |
| 그 외 처리 못 한 예외 | 500 `COMMON500` (로그에 스택트레이스) |

## 데이터

### 테이블

```
category (대분류) 1 ──< N category (소분류)   parent_id → category.id
category (소분류) 1 ──< N product             product.category_id → category.id
coupon 1 ──< N coupon_history                 (coupon_id, user_id) 유니크
```

- **category**: 대분류 11개, 소분류 45개 (2단계 고정)
  - id 규칙: 대분류 `1~11`, 소분류 `대분류 id × 100 + 순번` (예: `101` = 과자·간식 > 과자·쿠키)
- **product**: HACCP 제품 정보 14,602건
  - 상품은 소분류에만 연결됩니다. 원래 API 의 유형명은 `raw_category` 에 그대로 보관합니다.
  - `product_gb` (식품 / 축산물) 는 카테고리가 아니라 필터 조건으로 씁니다.
  - `price`, `stock_quantity` 는 원본 데이터에 없어서 생성한 더미 값입니다 (`PricePolicy`).

### 상품 데이터 적재 (`product/importer`)

공공데이터포털 HACCP 제품정보 API → `product` 테이블. 평소 서버 실행 때는 돌지 않고, 플래그를 줄 때만 실행됩니다.

| 클래스 | 역할 |
|---|---|
| `haccp/HaccpClient` | API 호출. 게이트웨이가 가끔 504 를 주기 때문에 15초 타임아웃 후 재시도 |
| `ProductImportService` | 전체 페이지 적재(`importAll`), 카테고리 재분류(`reclassifyAll`) |
| `PricePolicy` | 카테고리별 가격 범위 안에서 가격·재고 생성 (같은 상품은 항상 같은 값) |
| `category/service/CategoryClassifier` | 원본 유형명 561종 → 소분류 매핑 규칙. **규칙은 위에서부터 먼저 걸리는 것이 우선** |

```bash
# 전체 적재 (약 1~2분, 재실행해도 중복 없음, 기존 가격·재고는 유지)
./gradlew bootRun --args='--haccp.import.enabled=true --spring.main.web-application-type=none'

# CategoryClassifier 규칙을 고친 뒤 기존 상품에 다시 적용 (API 호출 없음)
./gradlew bootRun --args='--product.reclassify.enabled=true --spring.main.web-application-type=none'
```

## 로컬 실행

```bash
cp .env.example .env              # 값 채우기 (HACCP_SERVICE_KEY 는 팀원에게 받기)
docker compose up -d              # MySQL, Redis
./gradlew bootRun
```

- Swagger: http://localhost:8080/swagger-ui.html
- `docker/mysql/init/*.sql` 은 **DB 볼륨이 처음 만들어질 때만** 실행됩니다.
  SQL 을 바꾼 뒤 처음부터 다시 만들려면 `docker compose down -v && docker compose up -d` (데이터 삭제됨, 상품은 다시 적재)

## API

| Method | URI | 설명 |
|---|---|---|
| GET | `/api/categories` | 카테고리 트리 (대분류 + 소분류 + 상품 수) |
| GET | `/api/products` | 상품 목록 (`categoryId`, `productGb`, `keyword`, `sort`, `page`, `size`) |
| GET | `/api/products/{productId}` | 상품 상세 |
| GET | `/ping` | Redis 연결 확인 (세팅 확인용) |

자세한 파라미터와 응답은 Swagger 를 봅니다.
