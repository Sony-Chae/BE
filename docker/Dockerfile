# 빌드 컨텍스트는 프로젝트 루트: docker build -f docker/Dockerfile .

# ---------- 빌드: 소스 → app.jar ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
COPY src ./src
# 테스트는 로컬 MySQL·Redis 가 있어야 돌아서 여기서는 건너뛴다.
# 캐시 마운트 덕분에 다음 배포부터는 라이브러리를 다시 받지 않는다
RUN --mount=type=cache,target=/root/.gradle \
    sh ./gradlew bootJar --no-daemon -x test

# ---------- 실행: JRE + app.jar 만 ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

ENV TZ=Asia/Seoul

RUN groupadd --system spring && useradd --system --gid spring spring
COPY --from=build /app/build/libs/*.jar app.jar
USER spring

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
