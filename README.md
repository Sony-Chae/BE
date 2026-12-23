# SonChae BE

재고관리 커머스 서비스 백엔드

Spring Boot 4.1 · Java 21 · MyBatis · MySQL 8.4 · Redis 7.4 · Spring Security + JWT · springdoc(Swagger)

## 빠른 시작

```bash
cp .env.example .env      # 값 채우기 (HACCP_SERVICE_KEY, KAKAO_* 는 팀원에게 받기)
                          # JWT_SECRET 은 openssl rand -base64 32 로 생성
docker compose up -d      # MySQL, Redis
./gradlew bootRun
```

- Swagger: http://localhost:8080/swagger-ui.html
- 처음 DB 를 띄우면 상품 테이블이 비어 있습니다. [상품 데이터 적재](#상품-데이터-적재-productimporter) 를 한 번 실행해주세요.
- 테이블은 앱이 뜰 때 **Flyway** 가 만듭니다 (`src/main/resources/db/migration`). 다른 사람이 추가한 스키마 변경도 pull 후 앱만 다시 띄우면 자동 적용됩니다. → [DB 마이그레이션 (Flyway)](#db-마이그레이션-flyway)
- 처음부터 다시 만들려면 `docker compose down -v && docker compose up -d` 후 앱 실행 (데이터 삭제됨, 상품은 다시 적재)

## API

| Method | URI | 설명 |
|---|---|---|
| GET | `/api/categories` | 카테고리 트리 (대분류 + 소분류 + 상품 수) |
| GET | `/api/products` | 상품 목록 무한스크롤 (`categoryId`, `productGb`, `keyword`, `includeSoldOut`, `discountOnly`, `sort`, `cursor`, `size`). 품절 기본 제외 |
| GET | `/api/products/count` | 상품 총 개수 (목록과 같은 필터) |
| GET | `/api/products/suggestions` | 검색어 자동완성 (`keyword`). 품절 제외, 상품명·카테고리 최대 5개 |
| GET | `/api/products/best-sellers` | 최근 3일 많이 팔린 상품 순위 (결제 완료 수량 기준, 최대 10개, 1분마다 갱신). 취소 주문·품절 상품 제외 |
| GET | `/api/products/{productId}/restock-subscriptions` | 재입고 알림을 신청했는지 (비로그인이면 false) |
| POST | `/api/products/{productId}/restock-subscriptions` | 🔒 재입고 알림 신청 (품절 상품만, 1회용) |
| DELETE | `/api/products/{productId}/restock-subscriptions` | 🔒 재입고 알림 신청 취소 |
| POST | `/api/admin/products/{productId}/restocks` | 🔒 입고 (관리자, `quantity`). 재입고 알림 신청자가 있으면 알림 |
| GET | `/api/users/me/notifications` | 🔒 내 알림 목록 무한스크롤 (`cursor`, `size`) |
| GET | `/api/users/me/notifications/unread-count` | 🔒 안 읽은 알림 수 |
| POST | `/api/users/me/notifications/{notificationId}/read` | 🔒 알림 읽음 처리 |
| POST | `/api/users/me/notifications/read-all` | 🔒 알림 모두 읽음 처리 |
| GET | `/api/users/me/notification-settings` | 🔒 알림 설정 조회 (바꾼 적 없으면 켜짐) |
| PUT | `/api/users/me/notification-settings` | 🔒 알림 켜기·끄기 (`enabled`). 끄면 새 알림이 생기지 않음 |
| GET | `/api/users/me/notifications/stream` | 🔒 실시간 알림 연결 (SSE). 새 알림이 오면 `notification` 이벤트 |
| GET | `/api/products/{productId}` | 상품 상세 |
| GET | `/ping` | Redis 연결 확인 (세팅 확인용) |
| POST | `/api/auth/kakao` | 카카오 인가 코드로 로그인 (첫 로그인 시 자동 가입) |
| POST | `/api/auth/reissue` | `refreshToken` 쿠키로 액세스 토큰 재발급 (쿠키도 교체) |
| POST | `/api/auth/logout` | 리프레시 토큰 폐기 + 쿠키 삭제 |
| GET | `/api/users/me` | 🔒 내 정보 |
| DELETE | `/api/users/me` | 🔒 회원 탈퇴. 개인정보·장바구니·알림 등은 지우고 주문·결제 이력은 남김 + 쿠키 삭제 |
| GET | `/api/allergens` | 알레르기 선택 화면 목록 (23종 + 묶음: 갑각류 → 게·새우). `labelRequired=false` 는 원재료로만 거름 |
| GET | `/api/users/me/allergens` | 🔒 내 알레르기 (저장한 적 없으면 빈 목록) |
| PUT | `/api/users/me/allergens` | 🔒 내 알레르기 바꾸기 (`allergenIds`). 보낸 목록으로 통째로 교체, 빈 배열이면 모두 해제 |
| GET | `/api/users/me/recent-searches` | 🔒 최근 검색어 (최신순 최대 6개). 로그인 상태로 상품을 `keyword` 검색하면 자동 저장 (결과 0건 제외) |
| DELETE | `/api/users/me/recent-searches?keyword=` | 🔒 최근 검색어 1개 삭제 |
| DELETE | `/api/users/me/recent-searches` | 🔒 최근 검색어 전체 삭제 |
| GET | `/api/popular-searches` | 인기 검색어 (최근 24시간, 상위 10개, 5분마다 갱신) |
| POST | `/api/cart/items` | 🔒 장바구니 담기 (같은 상품이면 **기존 수량에 더해짐**) |
| GET | `/api/cart` | 🔒 장바구니 조회 (상품 금액 합계 포함) |
| PATCH | `/api/cart/items/{cartItemId}` | 🔒 수량 변경 (증감이 아니라 **최종값**) |
| DELETE | `/api/cart/items/{cartItemId}` | 🔒 장바구니 상품 삭제 |
| POST | `/api/orders` | 🔒 주문서 생성 (`items` = 상품 목록 + 수량). 금액은 서버가 계산, 재고 부족은 409 + `details` |
| GET | `/api/orders/{orderId}` | 🔒 주문 상세 (주문 상품·금액 구성·`payable`) |
| GET | `/api/orders/{orderId}/coupons` | 🔒 주문서에서 고를 수 있는 쿠폰과 예상 할인 금액 (할인 큰 순, 최소 금액 미달은 `applicable=false`) |
| PUT | `/api/orders/{orderId}/coupons` | 🔒 주문서에 쿠폰 적용 (`couponHistoryIds`). 카테고리당 1장, 전체 상품 쿠폰은 단독 사용. 보낸 목록으로 통째로 교체, 빈 배열이면 모두 해제 |
| POST | `/api/orders/{orderId}/payments` | 🔒 잔액 결제 (`method: WALLET`). 금액은 주문서가 확정한 값. `clearCartItemIds` 를 주면 성공 후 장바구니에서 지운다 |
| POST | `/api/orders/{orderId}/cancel` | 🔒 주문 취소. `PENDING` 은 상태만, `PAID` 는 **잔액·재고·쿠폰 복구**까지 |
| GET | `/api/wallet` | 🔒 잔액 (거래가 없으면 0) |
| GET | `/api/wallet/ledger` | 🔒 잔액 변동 내역 무한스크롤 (`cursor`, `size`) |
| GET | `/api/users/me/orders` | 🔒 내 주문 목록 무한스크롤 (`cursor`, `size`). 대표 상품 + 항목 수 |
| GET | `/api/coupons` | 발급 마감 안 된 쿠폰 목록 무한스크롤 (`cursor`, `size`). 오픈 시각 순 |
| GET | `/api/coupons/today` | 오늘의 회차 쿠폰 (12·14·16·20시). 남은 시간·남은 수량, 로그인하면 내가 받았는지(`issued`) |
| GET | `/api/coupons/{couponId}` | 쿠폰 상세 (상태·남은 수량) |
| GET | `/api/coupons/{couponId}/stock` | 남은 수량 폴링용 (상태·수량만, 서버 1초 캐시) |
| POST | `/api/admin/coupons` | 🔒 쿠폰 생성 (관리자) |
| POST | `/api/users/me/coupons` | 🔒 선착순 쿠폰 받기 (`couponId`). 1인 1매 |
| GET | `/api/users/me/coupons` | 🔒 내 쿠폰 목록 무한스크롤 (`status`=AVAILABLE·USED·EXPIRED, 비우면 전체). 받은 순서 최신순 |
| GET | `/api/ai-cart/menu-ingredients` | 🔒 메뉴의 재료 목록 (`menu`). 처음이면 LLM 이 만들어 저장 |
| GET | `/api/ai-cart/menu-ingredients/{menuIngredientId}/candidates` | 🔒 메뉴 재료 하나의 후보 상품 (`allergies`, `excludeProductIds`, `cursor`, `size`). 대신할 상품은 빠짐 |
| GET | `/api/ai-cart/substitutes` | 🔒 메뉴의 재료를 대신할 상품 (`menu`, `allergies`). 완제품(`readyMeals`)·일부(`partials`, 대신하는 재료 포함). 재고 0·알레르기 포함·표시 없음(확인 필요)은 뺌 |
| POST | `/api/ai-cart/drafts` | 🔒 요청 문장으로 장바구니 초안 만들기 (`message`). 처음 보는 메뉴면 `PREPARING` 으로 돌려주고 끝나면 알림 |
| GET | `/api/ai-cart/drafts/{draftId}` | 🔒 초안 조회: 메뉴별 필요한 재료(구분·기준), 담긴 상품(판정·대신하는 재료·들어 있는 재료), 안내 문구 |
| PATCH | `/api/ai-cart/drafts/{draftId}` | 🔒 초안 바꾸기 (`version`, `changes`: 칸 상태·직접 요리·고정·알레르기) 후 다시 계산 |
| POST | `/api/ai-cart/drafts/{draftId}/commit` | 🔒 초안 담기: 초안 상품을 장바구니에 한 번에 담고 초안을 끝냄 (`version`, `onExisting`). 이미 있는 상품은 409 + `details` 로 묻고 `ADD`(더하기)·`REPLACE`(바꾸기) 로 다시 보냄 |
| POST | `/api/ai-cart/drafts/{draftId}/copy` | 🔒 초안 복제: 같은 메뉴·재료 상태·담긴 상품으로 새 초안 (LLM 없음). 결제한 초안(`paidOrderId`)은 바꾸기·대화·담기가 409 `AICART409-DRAFT_PAID` 라 복제본에서 고친다 |
| POST | `/dev/tokens?count=N` | 부하 테스트용 더미 회원 + 액세스 토큰 일괄 발급 (**loadtest 프로필 전용**) |

🔒 는 `Authorization: Bearer {accessToken}` 이 필요합니다. 자세한 파라미터와 응답은 Swagger 를 봅니다.
(Swagger 우측 상단 Authorize 에 액세스 토큰을 넣으면 모든 요청에 헤더가 붙습니다.)

## 인증

```
[프론트] 카카오 인가 페이지 → redirect_uri 로 인가 코드 수신
   → POST /api/auth/kakao { authorizationCode }
[서버]  카카오 토큰 교환 → /v2/user/me 조회 → users 조회/가입 → JWT 발급
   ← body { accessToken (15분) }
     Set-Cookie: refreshToken (14일); HttpOnly; Secure; SameSite=Lax; Path=/api/auth
```

**웹 클라이언트 규칙**

- 액세스 토큰은 **메모리(상태)에만** 두고 `Authorization: Bearer` 헤더로 보냅니다. localStorage 에 저장하지 않습니다.
- 리프레시 토큰은 HttpOnly 쿠키라 JS 에서 보이지 않습니다. 브라우저가 `/api/auth/**` 요청에만 자동으로 붙입니다.
- `/api/auth/**` 호출은 `fetch(url, { method: 'POST', credentials: 'include' })` (axios 는 `withCredentials: true`).
- 새로고침하면 메모리의 액세스 토큰이 사라지므로 앱 시작 시 `/api/auth/reissue` 를 한 번 호출합니다. 401 이면 비로그인 상태입니다.
- API 가 `AUTH401-EXPIRED_ACCESS_TOKEN` 을 주면 `/api/auth/reissue` 후 원래 요청을 다시 보냅니다.
- 로그아웃은 `/api/auth/logout` 호출 후 메모리의 액세스 토큰을 버립니다.

| 쿠키 설정 | 기본값 | 언제 바꾸나 |
|---|---|---|
| `REFRESH_COOKIE_SECURE` | `true` | Chrome·Firefox 는 `http://localhost` 에서도 Secure 쿠키를 받습니다. 다른 http 환경에서 테스트할 때만 `false` |
| `REFRESH_COOKIE_SAME_SITE` | `Lax` | 프론트와 API 도메인이 완전히 다른 사이트(`xxx.vercel.app` ↔ `api.yyy.com`)면 `None` |

- **필터는 서명·만료만 검증합니다 (Redis/DB 접근 0회).** 부하 테스트에서 인증 비용이 재고 차감 측정값에 섞이지 않게 하기 위해서입니다.
  - 권한(`ROLE_USER` / `ROLE_ADMIN`)은 액세스 토큰의 `role` claim 에서 읽습니다. 권한 변경은 재발급 때 반영됩니다.
  - 액세스 토큰 블랙리스트가 없어서 로그아웃 후에도 액세스 토큰은 만료(15분)까지 유효합니다. 짧은 TTL 로 감수하는 트레이드오프입니다.
- 리프레시 토큰은 Redis `auth:refresh:{jti}` → userId 로 저장하고, 재발급할 때마다 교체(rotation)합니다. 이미 쓴 토큰을 다시 보내면 401 입니다.
- 로그아웃하면 Redis 키를 지우고 `Max-Age=0` 쿠키로 브라우저 쿠키도 지웁니다. 쿠키가 없거나 만료된 토큰이어도 항상 204 입니다.
- 공개 경로는 `SecurityConfig` 의 `PUBLIC_PATHS`, `PUBLIC_GET_PATHS` 에 있습니다. 그 외는 로그인 필요, `/api/admin/**` 는 `ROLE_ADMIN`.
- 컨트롤러에서 로그인 회원 id 는 `@LoginUser Long userId` 로 받습니다.

| 상황 | 응답 |
|---|---|
| 토큰 없음 | 401 `AUTH401-EMPTY_TOKEN` |
| 액세스 토큰 만료 | 401 `AUTH401-EXPIRED_ACCESS_TOKEN` → `/api/auth/reissue` 호출 |
| 위조·형식 오류 | 401 `AUTH401-INVALID_TOKEN` |
| 권한 부족 | 403 `AUTH403-FORBIDDEN` |
| 재발급 시 쿠키 없음 | 401 `AUTH401-EMPTY_REFRESH_TOKEN` → 다시 로그인 |
| 재발급 시 이미 사용·로그아웃된 토큰 | 401 `AUTH401-INVALID_REFRESH_TOKEN` → 다시 로그인 |

### 부하 테스트 프로필 (`loadtest`)

```bash
./gradlew bootRun --args='--spring.profiles.active=loadtest'
curl -X POST 'localhost:8080/dev/tokens?count=1000'   # [{ "userId": 1, "accessToken": "..." }, ...]
```

- 액세스 토큰 유효기간이 6시간으로 늘어납니다 (`application-loadtest.yml`).
- `/dev/tokens` 는 `provider = DUMMY` 회원을 count 명까지 만들고 토큰을 돌려줍니다. 다시 호출하면 같은 회원을 재사용합니다.
- 다른 프로필에서는 컨트롤러 빈이 생성되지 않아 404 입니다. k6 사용법은 [`k6/README.md`](k6/README.md).

### 쿠폰 발급 설정 (실험용 스위치)

쿠폰 받기(`POST /api/users/me/coupons`)는 동시성 실험을 위해 설정으로 방식을 바꿉니다. 기본값이 배포용이고, 아무것도 안 바꾸면 Kafka 없이 동작합니다.

| 설정 (환경변수) | 값 | 하는 일 |
|---|---|---|
| `coupon.issue.gate` (`COUPON_ISSUE_GATE`) | **`redis`** / `none` | DB 앞 관문. `redis`는 Redis 에서 수량·중복을 먼저 걸러 당첨자만 DB 로 보냄. `none`은 모든 요청이 DB 로 감 |
| `coupon.issue.strategy` (`COUPON_ISSUE_STRATEGY`) | **`conditional-update`** / `pessimistic-lock` / `no-lock` | DB 에서 수량을 올리는 방식. `no-lock`은 초과 발급 비교용이라 `loadtest` 프로필에서만 켜짐 |
| `coupon.issue.mode` (`COUPON_ISSUE_MODE`) | **`sync`** / `kafka` | 관문 통과 뒤 저장. `sync`는 요청 안에서 바로 저장(201). `kafka`는 Kafka 로 보내고 202, 컨슈머가 최대 500건씩 모아 한 번에 저장 |

굵은 값이 기본값입니다. 방식별 측정 결과는 [`k6/README.md`](k6/README.md).

**프로필 두 종류를 헷갈리지 않게:**

| | 무엇을 켜나 | 켜는 법 |
|---|---|---|
| Spring 프로필 `loadtest` | 앱 동작 (`/dev/*` API, 긴 토큰, `no-lock`) | `--spring.profiles.active=loadtest` |
| compose 프로필 `monitoring` | Prometheus·Grafana 컨테이너 | `docker compose --profile monitoring up -d` |
| compose 프로필 `kafka` | Kafka 컨테이너 (`localhost:9092`) | `docker compose --profile kafka up -d` |

Kafka 모드는 **컨테이너(`--profile kafka`)와 앱 설정(`COUPON_ISSUE_MODE=kafka`)을 둘 다** 켜야 합니다. `sync`로 띄우면 Kafka 관련 빈이 만들어지지 않아 브로커가 없어도 됩니다.

> **알려진 한계 (Kafka 모드):** 저장 중 예외가 나면 배치를 1초 간격으로 3번 더 시도하고, 그래도 실패하면 배치 전체를 `coupon-issue.DLT`로 옮긴 뒤 넘어갑니다. DB가 몇 초 멈추는 일시적인 장애도 DLT로 가고, DLT는 자동으로 다시 처리하지 않습니다 (202를 받았지만 쿠폰이 없는 상태). 개선 방향: 일시적인 오류는 DLT로 보내지 않고 계속 재시도해서 Kafka에 쌓아 두고, 데이터 오류만 그 메시지 1건씩 DLT로 보냅니다. 측정할 때는 Grafana의 DLT 수가 0인지 확인합니다.

### 모니터링 (Prometheus + Grafana)

```bash
docker compose --profile monitoring up -d   # MySQL, Redis + Prometheus(:9090), Grafana(:3000)
```

- 평소 `docker compose up -d` 로는 뜨지 않습니다. 부하 테스트할 때만 `--profile monitoring` 을 붙입니다.
- Prometheus 가 호스트에서 띄운 앱의 지표(`localhost:8081/actuator/prometheus`)를 **1초마다** 수집합니다.
  - 지표는 API(8080)와 **다른 포트**로 나갑니다. API 스레드가 꽉 차도 수집이 끊기지 않게 하려는 것입니다 (`management.server.port`).
- http://localhost:3000 을 열면 로그인 없이 **SonChae 부하 테스트** 대시보드가 바로 열립니다 (로컬 전용 설정).
  - k6: 보낸 요청, 응답 시간, 쿠폰 응답 코드, 못 보낸 요청 (`./k6/run.sh` 로 실행했을 때)
  - 서버: API별 요청·응답 시간·에러, DB 커넥션 풀(사용 중·대기·타임아웃), Tomcat 스레드, CPU·힙·GC
- 대시보드를 고쳐서 남기려면 Grafana 에서 JSON 을 내려받아 `docker/monitoring/grafana/dashboards/sonchae.json` 에 덮어씁니다.
- 끄기: `docker compose --profile monitoring stop prometheus grafana` (수집한 기록은 볼륨에 14일 남습니다)

## 배포

EC2 한 대에서 Docker Compose 로 **Caddy, Spring, MySQL, Redis** 4개를 띄웁니다. HTTPS 는 Caddy 가 맡고 인증서도 자동으로 발급·갱신합니다. Kafka 와 모니터링은 띄우지 않습니다.

```
브라우저 ─HTTPS→ EC2 [ caddy:443 → app:8080 → mysql, redis ]
```

| 파일 | 역할 |
|---|---|
| `docker/Dockerfile` | 소스 → `app.jar` → 실행용 이미지 |
| `docker/Caddyfile` | 도메인으로 온 요청을 앱으로 넘기는 설정 |
| `docker/docker-compose.prod.yml` | 컨테이너 4개 설정 (루트의 `docker-compose.yml` 은 로컬 개발용) |
| `docker/deploy.sh` | `.env` 확인 → 빌드 → 실행 → 정상 응답 확인 |
| `.env.prod.example` | 서버 `.env` 양식 |

### 처음 배포

서버는 메모리 2GB + swap 2GB 이상, Docker 와 Compose 플러그인이 필요합니다.

```bash
cp .env.prod.example .env   # 값 채우기
./docker/deploy.sh
```

로컬 DB 를 그대로 옮기려면 **`deploy.sh` 를 실행하기 전에** 덤프를 넣습니다. Flyway 이력도 함께 옮겨져 이미 적용된 변경은 건너뜁니다.

```bash
# 로컬: 덤프 생성 후 서버로 복사 (회원 정보가 있으니 git 에 올리지 않는다)
docker exec sonchae-mysql mysqldump -uroot -proot --single-transaction --no-tablespaces sonchae > sonchae.sql
scp -i 키.pem sonchae.sql ubuntu@서버IP:~/

# 서버: MySQL 만 먼저 띄우고 넣기
docker compose --env-file .env -f docker/docker-compose.prod.yml up -d --wait mysql
docker compose --env-file .env -f docker/docker-compose.prod.yml exec -T mysql \
  sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' < ~/sonchae.sql
./docker/deploy.sh
```

### 자동 배포

`develop` 에 머지하면 GitHub Actions(`.github/workflows/deploy.yml`)가 서버에서 `git pull` 과 `deploy.sh` 를 실행합니다. 앱과 상관없는 변경(문서, k6 등)은 배포하지 않습니다. Actions 탭에서 직접 실행할 수도 있습니다.

- 실패하면 서버에서 `tail -100 ~/deploy.log` 로 원인을 봅니다. 저장소가 공개라 로그는 Actions 화면에 출력하지 않습니다.
- 접속 키는 저장소 Secret `EC2_DEPLOY_KEY` 에 있습니다. 서버의 `~/.ssh/authorized_keys` 에서 이 키로는 배포 명령만 실행되게 막아 둡니다.

```
restrict,command="cd ~/BE && git pull --ff-only > ~/deploy.log 2>&1 && ./docker/deploy.sh >> ~/deploy.log 2>&1" ssh-ed25519 AAAA... github-actions-deploy
```

### 직접 배포

`.env` 만 바꿨거나 자동 배포를 쓸 수 없을 때 서버에서 실행합니다.

```bash
git pull && ./docker/deploy.sh
```

데이터는 볼륨에 남습니다. `docker compose ... down -v` 는 **DB 까지 지우므로** 쓰지 않습니다.

### 도메인 · 보안 그룹

`deploy.sh` 를 실행하기 전에 해 둡니다. 도메인이 서버를 가리키지 않거나 80·443 이 막혀 있으면 인증서가 발급되지 않습니다.

- DNS: A 레코드 `api` → EC2 탄력적 IP. 확인은 `nslookup api.내도메인`
- 보안 그룹: 80, 443 은 전체 허용. 22 도 GitHub Actions 가 접속할 수 있게 전체 허용하되, 비밀번호 접속은 막고 키로만 접속합니다. 8080 은 열지 않습니다 (서버 안에서만 접속됨).
- `.env` 의 `API_DOMAIN` 에 `https://` 없이 도메인만 적습니다.
- HTTPS 가 안 되면 인증서 로그를 봅니다: `docker compose --env-file .env -f docker/docker-compose.prod.yml logs caddy`

## 프로젝트 구조

### 디렉터리

```
SonChae/
├─ docker-compose.yml          MySQL, Redis 컨테이너 (+ monitoring 프로필: Prometheus, Grafana)
├─ docker/monitoring/          Prometheus 수집 설정, Grafana 데이터소스·대시보드
├─ docker/mysql/experiment/    부하 테스트용 일시 변경 SQL (Flyway 이력에 넣지 않음, 직접 실행·원복)
├─ k6/                         부하 테스트 스크립트
├─ .env.example                환경 변수 목록 (복사해서 .env 로 사용)
└─ src/main/
    ├─ java/com/sonchae/
    │   ├─ global/             여러 도메인이 함께 쓰는 코드
    │   ├─ category/           카테고리 도메인
    │   ├─ product/            상품 도메인
    │   ├─ coupon/             쿠폰 도메인
    │   ├─ notification/       알림 저장, 실시간 전달(SSE), 재입고 알림 신청
    │   ├─ user/               회원 도메인
    │   └─ auth/               카카오 로그인, 토큰 재발급, /dev/tokens
    └─ resources/
        ├─ application.yml
        └─ mapper/             MyBatis SQL (XxxMapper.xml)
```

### 도메인 패키지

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

새 도메인을 추가할 때

1. `src/main/resources/db/migration/` 에 `V{yyyyMMddHHmm}__create_xxx.sql` 추가 ([DB 마이그레이션 (Flyway)](#db-마이그레이션-flyway))
2. `xxx/domain`, `xxx/mapper/XxxMapper.java`, `resources/mapper/XxxMapper.xml`
3. `xxx/service`
4. `xxx/controller` + `specification` + `dto/request`, `dto/response`
5. 에러 코드가 필요하면 `global/payload/code/error/XxxErrorCode.java`

### global 패키지

```
global/
├─ config/
│   ├─ MyBatisConfig.java       @Mapper 인터페이스 스캔
│   ├─ RedisConfig.java         StringRedisTemplate
│   ├─ SecurityConfig.java      인가 규칙, JWT 필터 등록, CORS
│   ├─ JwtConfig.java           서명 키, JwtParser
│   └─ OpenApiConfig.java       Swagger 기본 정보 + Bearer 인증
├─ security/
│   ├─ LoginUser.java           @LoginUser Long userId
│   ├─ jwt/                     JwtProvider(발급·검증), JwtAuthenticationFilter, JwtProperties
│   └─ handler/                 401 EntryPoint, 403 AccessDeniedHandler
├─ common/
│   └─ CursorResponse.java      무한스크롤 목록 응답 공통 형식 (content, nextCursor, hasNext)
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
product 1 ── 1 stock                          stock.product_id → product.id
product 1 ──< N stock_history                 재고 변동 이력 (논리적 FK)
coupon 1 ──< N coupon_history                 (coupon_id, user_id) 유니크
users                                         (provider, provider_id) 유니크

product 1 ──< N restock_subscription          (product_id, user_id) 유니크. 알림을 보내면 지운다 (논리적 FK)
users 1 ──< N notification                    받은 알림 (논리적 FK)
users 1 ── 0..1 notification_setting          알림 켜기·끄기. 행이 없으면 켜짐 (논리적 FK)
users 1 ──< N cart_item                       (user_id, product_id) 유니크, 논리적 FK
users 1 ──< N orders                          논리적 FK
orders 1 ──< N order_item                     (order_id, product_id) 유니크
order_item N >── 1 coupon_history              주문서에서 고른 쿠폰. 1장이 대상 카테고리 상품 여러 개에 걸린다
orders 1 ──< N coupon_history                 used_order_id (논리적 FK). 결제할 때 조건부 UPDATE → 쿠폰 1회 사용 보장
orders 1 ──< N order_payment                  결제 시도. 실패 재시도가 쌓인다

users 1 ── 1 wallet                           잔액 (논리적 FK)
users 1 ──< N wallet_ledger                   잔액 변화 이력 (논리적 FK)
users 1 ──< N wallet_charge                   충전 (논리적 FK)
wallet_charge 1 ── 1 pg_transaction           충전은 항상 PG 를 거친다
order_payment 1 ── 1 pg_transaction           method = TOSS 일 때만 (WALLET 은 NULL)
pg_webhook_log                                웹훅 원문. FK 없음 (의도적)
```

**FK 정책 — 핫 로우를 가리키는 FK 는 걸지 않습니다 (논리적 FK).**

| 참조 | 물리 FK | 이유 |
|---|---|---|
| `users` | **없음** | `user_id` 는 토큰에서 꺼낸 값이라 위조 경로가 없습니다. FK 가 있으면 결제 1건(`orders`·`wallet`·`wallet_ledger`)에 `users` 행에 공유 락이 3번 걸려 부하 측정에 섞입니다 |
| `product` | **없음** | 인기 상품 1개에 요청이 몰리면 그 행에 공유 락이 쌓입니다. 상품 존재 검증은 가격·재고를 조회할 때 자연히 일어납니다 |
| `orders`·`pg_transaction`·`coupon_history` | **있음** | 요청마다 다른 행이라 경합이 없고, 클라이언트가 보내는 값이라 검증이 필요합니다 |

FK 유무가 처리량에 미치는 영향은 부하 테스트에서 측정해 결정합니다. 고아 행은 검증 쿼리로 확인합니다.

- **users**: 카카오 단일 소셜 로그인이라 소셜 계정 테이블을 분리하지 않고 `provider`, `provider_id` 를 직접 둡니다.
  - `email` 은 카카오 동의 항목이라 NULL 일 수 있습니다.
  - `provider = DUMMY` 는 `/dev/tokens` 가 만든 부하 테스트 회원입니다.
  - 테이블명은 MySQL 키워드 `USER` 를 피해 `users` 입니다.
  - 다른 테이블과 FK 를 걸지 않습니다. INSERT 마다 부모 행 확인·공유 락이 붙어 부하 테스트 측정에 섞이기 때문입니다.

- **category**: 대분류 11개, 소분류 45개 (2단계 고정)
  - id 규칙: 대분류 `1~11`, 소분류 `대분류 id × 100 + 순번` (예: `101` = 과자·간식 > 과자·쿠키)
- **product**: HACCP 제품 정보 14,602건
  - 상품은 소분류에만 연결됩니다. 원래 API 의 유형명은 `raw_category` 에 그대로 보관합니다.
  - `product_gb` (식품 / 축산물) 는 카테고리가 아니라 필터 조건으로 씁니다.
  - `price` 와 `stock.quantity` 는 원본 데이터에 없어서 생성한 더미 값입니다 (`PricePolicy`).
- **stock**: 상품별 재고 (product 와 1:1)
  - 주문·입고마다 바뀌는 값이라 거의 안 바뀌는 상품 정보와 행을 나눴습니다. 재고 차감 락이 상품 행에 걸리지 않습니다.
  - 적재 시 모든 상품에 최소 5개(`PricePolicy.MIN_STOCK`) ~ 300개를 넣습니다. `quantity >= 0` CHECK 제약으로 음수 재고는 DB 에서도 막습니다.

### DB 마이그레이션 (Flyway)

스키마 변경은 전부 `src/main/resources/db/migration` 의 SQL 파일로 관리하고, 앱이 뜰 때 Flyway 가 아직 적용 안 된 버전만 순서대로 실행합니다. 적용 이력은 DB 의 `flyway_schema_history` 테이블에 남습니다.

| 파일 | 내용 |
|---|---|
| `V1` ~ `V12` | Flyway 도입 전 `docker/mysql/init` 스크립트를 그대로 옮긴 초기 스키마 (coupon, category+시드, product, users, stock, cart, orders(+`order_item.original_price`), pg, wallet, order_payment, 쿠폰 할인, 상품 할인) |
| `V{yyyyMMddHHmm}__{설명}.sql` | 이후 모든 변경. 예: `V202612061530__add_order_memo.sql` |

규칙

- **버전은 작성 시각 타임스탬프** (`V202612061530__...`). 각자 브랜치에서 만들어도 번호가 겹치지 않습니다. 언더바는 **두 개**(`__`) 입니다.
- **한 번 merge 된 파일은 수정하지 않습니다.** 체크섬이 바뀌면 이미 적용한 DB 에서 앱이 뜨지 않습니다. 고칠 게 있으면 새 버전 파일을 추가하세요.
  - 아직 merge 전이고 내 로컬에만 적용됐다면: 파일을 고친 뒤 `DELETE FROM flyway_schema_history WHERE version = '...'` 하고 해당 변경을 손으로 되돌린 다음 다시 실행합니다.
- **파일 하나에 변경 하나.** MySQL 은 DDL 이 롤백되지 않아서, 중간에 실패하면 앞부분만 적용된 채 남습니다. 실패한 버전은 손으로 정리한 뒤 `flyway_schema_history` 의 실패 행(`success = 0`)을 지우고 다시 실행합니다.
- `out-of-order: true` 라서 내가 더 늦은 버전을 이미 적용했어도, 다른 사람 브랜치에서 들어온 이전 시각 버전이 적용됩니다. 그러니 **서로의 변경에 의존하는 마이그레이션은 상대 PR 이 merge 된 뒤** 만드세요.
- `./gradlew build`·`test` 는 **테스트 전용 DB `sonchae_test`** 와 Redis 1번 DB 를 씁니다. 없으면 자동으로 만들고, 개발용 데이터(`sonchae`)는 건드리지 않습니다. 테스트용 회원·상품은 `src/test/resources/db/testdata/` 에 있습니다.
- 부하 테스트처럼 되돌릴 일시적 변경은 마이그레이션이 아니라 `docker/mysql/experiment/` 에 둡니다.

Flyway 도입 전부터 쓰던 로컬 DB (한 번만)

init 스크립트로 만든 DB 는 테이블은 있는데 `flyway_schema_history` 가 없어서, 앱이 ``Found non-empty schema(s) `sonchae` but no schema history table`` 에러로 뜨지 않습니다.
`baseline-on-migrate` 를 일부러 꺼 두었습니다. 켜 두면 실제로 빠진 스키마가 있어도 "V12 까지 적용됨" 으로 기록하고 넘어가서, 빠진 부분이 영영 적용되지 않습니다.

**A. 새로 만들기 (가장 간단)**

```bash
docker compose down -v && docker compose up -d
./gradlew bootRun          # V1 ~ V12 자동 적용 (상품 데이터는 다시 적재)
```

**B. 데이터 유지**

1. 빠진 스키마가 있는지 확인합니다. **첫 줄이 17, 나머지가 모두 1** 이어야 V12 상태입니다. 볼륨을 만든 시점에 따라 테이블이 통째로 빠져 있을 수 있으니 컬럼만 보지 말고 테이블 수부터 확인하세요.
   ```sql
   SELECT COUNT(*) FROM information_schema.tables  WHERE table_schema = 'sonchae' AND table_name <> 'flyway_schema_history';         -- 17
   SELECT COUNT(*) FROM information_schema.tables  WHERE table_schema = 'sonchae' AND table_name = 'product_discount';               -- V12
   SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'sonchae' AND table_name = 'coupon'     AND column_name = 'discount_type';  -- V11
   SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'sonchae' AND table_name = 'order_item' AND column_name = 'original_price'; -- V7
   ```
   17 개: `cart_item` `category` `coupon` `coupon_history` `order_item` `order_payment` `orders` `pg_transaction` `pg_webhook_log` `product` `product_discount` `stock` `stock_history` `users` `wallet` `wallet_charge` `wallet_ledger`
2. 빠진 것을 직접 채웁니다.
   - **빠진 테이블**: V1~V10, V12 는 모두 `CREATE TABLE IF NOT EXISTS` 라서, 그 테이블을 만드는 V 파일을 그대로 실행하면 없는 테이블만 생깁니다.
   - **V11** (`coupon.discount_type` 등): V11 파일을 실행합니다. `ALTER` 라서 **컬럼이 없을 때만** 실행하세요.
     ```bash
     docker compose exec -T mysql mysql -usonchae -psonchae --default-character-set=utf8mb4 sonchae < src/main/resources/db/migration/V11__add_coupon_discount.sql
     ```
   - **V7 `original_price`** (`order_item` 테이블은 있는데 컬럼만 없을 때): 컬럼만 추가합니다. 주문 데이터가 있으면 기존 행은 `unit_price` 로 채웁니다.
     ```sql
     ALTER TABLE order_item ADD COLUMN original_price INT NULL COMMENT '주문 시점 정가 (product.price)' AFTER product_name;
     UPDATE order_item SET original_price = unit_price WHERE original_price IS NULL;
     ALTER TABLE order_item MODIFY original_price INT NOT NULL COMMENT '주문 시점 정가 (product.price)';
     ```
3. **딱 한 번** baseline 옵션을 켜고 실행해 V12 로 기록합니다. 이 단계를 빼먹으면 계속 같은 에러로 멈춥니다.
   ```bash
   ./gradlew bootRun --args='--spring.flyway.baseline-on-migrate=true --spring.flyway.baseline-version=12'
   ```
4. 이후로는 평소처럼 `./gradlew bootRun`. 새 버전 파일은 자동 적용됩니다.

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
