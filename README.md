<div align="center">

<img src="docs/images/chaesoni.png" width="180" alt="채소니 마스코트">

# 채소니

**건강·식단 맞춤형 AI 장보기 서비스**

메뉴만 말하면 재료를 모으고, 알레르기와 열량까지 확인해 장바구니를 채워 드립니다.

[서비스 바로가기](https://www.chaesony.store/) · [시연 영상](https://www.youtube.com/watch?v=MTbIsQXcrQ4) · [**선착순 쿠폰 고민 기록**](#선착순-쿠폰) · [프론트엔드 저장소](https://github.com/Sony-Chae/FE)

</div>

<br>

## 시연 영상

<div align="center">

<a href="https://www.youtube.com/watch?v=MTbIsQXcrQ4"><img src="docs/images/demo.gif" width="280" alt="부대찌개 해 먹을래 한마디로 AI 장바구니가 만들어지는 화면"></a>

이미지를 누르면 전체 시연 영상(3분)으로 이동합니다.

</div>

## 주요 기능

| 홈 | AI 장바구니 | 선착순 쿠폰 | 주문·결제 |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/screen-home.png" width="200" alt="홈 화면"> | <img src="docs/images/screen-ai-cart.png" width="200" alt="AI 장바구니 화면"> | <img src="docs/images/screen-coupon.png" width="200" alt="쿠폰 받기 화면"> | <img src="docs/images/screen-payment.png" width="200" alt="주문서와 결제 화면"> |
| 상품 검색, 인기 상품,<br>재입고 알림 | 메뉴에 맞는 재료 담기,<br>알레르기·열량 반영 | 하루 4회,<br>회차당 100장 | 쿠폰 적용,<br>잔액·토스 결제 |

상품은 식약처 공공데이터포털의 HACCP 제품정보 API에서 가져온 14,602건입니다. 가격과 재고는 원본에 없어 생성한 값을 씁니다.

## 기술 스택

| 구분 | 기술 |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Security + JWT, MyBatis, Spring AI (Claude) |
| Frontend | Vue 3, TypeScript, Vite, Pinia, Storybook |
| Data | MySQL 8.4, Redis 7.4, Flyway, Kafka (쿠폰 실험용) |
| Infra | AWS EC2, Docker Compose, Caddy, GitHub Actions, Vercel |
| Test · Monitoring | JUnit, k6, Prometheus, Grafana |

## 시스템 아키텍처

![시스템 아키텍처](docs/images/architecture.png)

- **Caddy**: 도메인만 적으면 HTTPS 인증서를 자동으로 발급·갱신해 Nginx + Certbot 대신 선택했습니다.
- **DB**: 시연 규모에 맞춰 RDS 대신 같은 서버의 컨테이너로 두고, 포트는 외부에 열지 않았습니다.
- **배포**: `develop`에 머지하면 GitHub Actions가 배포하고, 앱이 정상 응답하는지까지 확인합니다.

## ERD

핵심 테이블만 담았습니다.

![채소니 핵심 ERD](docs/images/erd.png)

- 주문마다 바뀌는 재고는 상품 테이블에서 분리해, 재고 락이 상품 행에 걸리지 않게 했습니다.
- 주문·장바구니·쿠폰 이력처럼 요청이 몰리는 테이블에서는 회원·상품으로 외래키를 걸지 않고 값으로만 연결했습니다(점선).

## 기술적 고민

### 선착순 쿠폰

<img src="docs/images/chaesoni-coupon.png" width="130" align="right" alt="쿠폰을 든 채소니">

> 쿠폰 100장에 수천 명이 동시에 몰리면?

목표는 두 가지였습니다. **준비한 수량만 정확히 나갈 것**, 그동안 **상품 조회 같은 다른 기능이 느려지지 않을 것**. 부하 테스트로 한계를 확인하고, 그 한계를 푸는 기술을 하나씩 더했습니다.

| 단계 | 해결한 것 | 남은 문제 |
|---|---|---|
| 1. 락 없음 | - | 100장짜리 쿠폰이 1,000장 발급됨 |
| 2. 비관락 | 정확히 100장만 발급 | 한 명이 쿠폰 행을 오래 잡고 있음 |
| 3. 조건부 UPDATE | 비관락보다 26% 빠름 (초당 567 → 712건) | 매진 뒤의 요청도 DB에서 줄을 섬 |
| 4. Redis Lua | 떨어질 요청을 DB 앞에서 거름<br>초당 12,000건에서 상품 조회 87~242 → 약 40ms | 당첨자가 많으면 DB가 다시 막힘 |
| 5. Kafka (실험) | 당첨자 저장을 묶어서 처리 | 응답과 저장 시점이 달라짐 |

실제 서비스는 회차당 100장 규모라 **4단계(Redis Lua + 조건부 UPDATE)** 로 운영합니다. Kafka는 신청자가 모두 당첨되는 상황을 가정해 규모를 키워 본 실험입니다.

**바로 저장 vs Kafka로 저장** (초당 500건씩 10초, 쿠폰 10,000장)

| | 바로 저장 | Kafka로 저장 |
|---|---:|---:|
| Tomcat 스레드 (최대) | 200 / 200 | **19 / 200** |
| DB 커밋 | 3,533회 | **646회** |
| 커넥션 대기 (최대) | 190 | **7** |
| 상품 조회 p95 (최대) | 3.2초 | **0.53초** |
| 500 에러 | 90건 | **0건** |

부하 도구와 서버를 한 PC에서 함께 돌린 결과라, 운영 성능이 아닌 방식 사이의 비교로만 봅니다.

**더 자세히 보기**

- [단계별 실험 기록 전체](k6/README.md#단계별-요약): 단계마다 무엇이 문제였고 무엇을 바꿨는지
- [Kafka 도입 전 기준 측정](k6/results/1211-baseline.md) · [Kafka 도입 후 비교](k6/results/1214-kafka.md): Grafana 그래프와 측정 환경의 한계
- 코드: [발급 진입점](src/main/java/com/sonchae/coupon/service/CouponIssueService.java) · [Redis Lua](src/main/resources/redis/coupon-enter.lua) · [발급 방식별 구현](src/main/java/com/sonchae/coupon/service/issuer) · [Kafka 저장](src/main/java/com/sonchae/coupon/kafka)

### AI 장바구니

> 재료 이름으로 검색하면, 고추장 자리에 초고추장이 담긴다

- **요리에 맞는 상품 고르기**: LLM이 재료마다 검색어, 특징어, 제외어, 기준 문장을 정하고, 그 기준으로 상품을 판정합니다.
- **적은 상품으로 요리 완성하기**: 부대찌개용소스 하나가 양념 네 가지를 대신하는 경우를 반영해, 상품 수가 가장 적은 조합을 찾습니다(DP).
- **알레르기 확인**: 알레르기 표시와 원재료를 함께 확인하고, 성분을 확인할 수 없는 상품은 담지 않습니다.

| 자체 정답 세트 기준 | 처음 | 개선 후 |
|---|---:|---:|
| 첫 추천 정확도 | 27% | **100%** |
| 정답 후보를 찾은 비율 | 64% | **91%** |
| 묶음 종류 정확도 | 63% | **92%** |
| 부대찌개에 담는 상품 수 | 7개 | **4개** |

코드: [aicart 패키지](src/main/java/com/sonchae/aicart)

## 팀원

| [채우경](https://github.com/wook099) | [손예슬](https://github.com/sonyeseul63) |
|:---:|:---:|
| <img src="https://github.com/wook099.png" width="100" alt="채우경"> | <img src="https://github.com/sonyeseul63.png" width="100" alt="손예슬"> |
| 회원·인증, **선착순 쿠폰**,<br>상품·검색·알림, 인프라 | 주문·결제, **AI 장바구니**,<br>디자인 시스템 |

## 실행 방법

Java 21과 Docker가 필요합니다.

```bash
cp .env.example .env      # 값 채우기
docker compose up -d      # MySQL, Redis
./gradlew bootRun         # http://localhost:8080/swagger-ui.html
```

처음 실행하면 상품 테이블이 비어 있습니다. 상품 데이터 적재, API 목록, 배포, DB 마이그레이션은 [개발 문서](docs/development.md)에 정리했습니다.
