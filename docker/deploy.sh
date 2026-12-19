#!/usr/bin/env bash
# 서버에서 앱을 배포한다. 처음이든 업데이트든 같은 명령이다.
#   git pull && ./docker/deploy.sh
# 테이블은 앱이 뜰 때 Flyway 가 만들고, MySQL·Redis 데이터는 볼륨에 남는다.
set -euo pipefail

cd "$(dirname "$0")/.."

if [[ ! -f .env ]]; then
  echo "오류: .env 가 없습니다. cp .env.prod.example .env 후 값을 채우세요." >&2
  exit 1
fi

env_value() {
  { grep -E "^$1=" .env || true; } | tail -n 1 | cut -d= -f2-
}

compose() {
  docker compose --env-file .env -f docker/docker-compose.prod.yml "$@"
}

echo "==> [1/4] .env 확인"
missing=()
for name in API_DOMAIN MYSQL_ROOT_PASSWORD DB_PASSWORD JWT_SECRET KAKAO_CLIENT_ID KAKAO_REDIRECT_URI \
            CORS_ALLOWED_ORIGINS TOSS_SECRET_KEY; do
  [[ -n "$(env_value "$name")" ]] || missing+=("$name")
done
if (( ${#missing[@]} > 0 )); then
  echo "오류: .env 에 값이 없습니다: ${missing[*]}" >&2
  exit 1
fi
if [[ "$(env_value API_DOMAIN)" == */* ]]; then
  echo "오류: API_DOMAIN 에는 https:// 나 / 없이 도메인만 적습니다. 예: api.example.com" >&2
  exit 1
fi
for name in KAKAO_REDIRECT_URI CORS_ALLOWED_ORIGINS; do
  if [[ "$(env_value "$name")" == *localhost* ]]; then
    echo "주의: $name 에 localhost 가 들어 있습니다. 배포한 프론트 주소가 맞는지 확인하세요." >&2
  fi
done

# 빌드하는 동안에는 기존 앱이 계속 돌고, 빌드가 실패하면 여기서 멈춘다
echo "==> [2/4] 앱 이미지 빌드"
compose build app

echo "==> [3/4] 실행 (앱이 정상 응답할 때까지 대기)"
if ! compose up -d --wait --wait-timeout 300; then
  echo "오류: 정상 상태가 되지 않았습니다. 최근 로그:" >&2
  compose ps >&2
  compose logs --tail=80 app >&2
  exit 1
fi

echo "==> [4/4] 이전 빌드의 이름 없는 이미지 정리"
docker image prune -f >/dev/null

compose ps
echo "배포 완료. 로그 보기: docker compose --env-file .env -f docker/docker-compose.prod.yml logs -f app"
