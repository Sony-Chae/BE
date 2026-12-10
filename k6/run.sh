#!/usr/bin/env bash
# k6 결과를 Prometheus 로도 보내 Grafana(localhost:3000) 에서 서버 지표와 한 화면에 본다.
# 먼저 docker compose --profile monitoring up -d 로 Prometheus 를 띄운다.
#
# 사용법: k6 run 대신 ./k6/run.sh 를 쓰고, 뒤는 똑같이 적는다.
#   ./k6/run.sh -e RATE=3000 -e QUANTITY=10000 k6/coupon-limit.js
#
# 끝나면 터미널 요약은 평소처럼 나온다. Prometheus 가 꺼져 있으면 k6 가 시작 전에 멈춘다.
set -euo pipefail

export K6_PROMETHEUS_RW_SERVER_URL="${K6_PROMETHEUS_RW_SERVER_URL:-http://localhost:9090/api/v1/write}"
export K6_PROMETHEUS_RW_PUSH_INTERVAL="${K6_PROMETHEUS_RW_PUSH_INTERVAL:-1s}"   # 서버 지표와 같은 1초 간격
export K6_PROMETHEUS_RW_TREND_STATS="${K6_PROMETHEUS_RW_TREND_STATS:-p(50),p(95),p(99),max}"

# testid 태그로 실행을 구분한다 (Grafana 에서 실행별로 골라 볼 때)
exec k6 run -o experimental-prometheus-rw --tag testid="$(date +%m%d-%H%M%S)" "$@"
