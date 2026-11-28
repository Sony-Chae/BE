# SonChae BE

재고관리 커머스 서비스 백엔드

Spring Boot 4.1 · Java 21 · MyBatis · MySQL 8.4 · Redis 7.4

## 빠른 시작

```bash
cp .env.example .env      # 값 채우기 (HACCP_SERVICE_KEY 는 팀원에게 받기)
docker compose up -d      # MySQL, Redis
./gradlew bootRun
```

Swagger: http://localhost:8080/swagger-ui.html

처음 DB 를 띄우면 상품 테이블이 비어 있습니다. 상품 데이터 적재 방법은 [프로젝트 구조 문서](docs/project-structure.md#상품-데이터-적재-productimporter) 를 봅니다.

## 문서

- [프로젝트 구조](docs/project-structure.md): 패키지 구조, 계층별 규칙, 응답·에러 형식, 테이블, 데이터 적재
- [Git 협업 규칙](docs/git-convention.md): 이슈 → 브랜치 → 커밋 → PR(develop) 흐름과 이름 규칙
