// 선착순 쿠폰 받기: 서로 다른 회원 USERS 명이 QUANTITY 장짜리 쿠폰 1개를 동시에 요청한다.
// 실행: k6 run k6/coupon-issue.js   (옵션: -e USERS=1000 -e VUS=200 -e QUANTITY=100)
import http from 'k6/http';
import exec from 'k6/execution';
import { Counter } from 'k6/metrics';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const USERS = Number(__ENV.USERS || 1000);
const VUS = Number(__ENV.VUS || 200);
const QUANTITY = Number(__ENV.QUANTITY || 100);

const issued = new Counter('coupon_issued');      // 201
const rejected = new Counter('coupon_rejected');  // 409 (소진)
const failed = new Counter('coupon_error');       // 그 외 (500, 타임아웃 등)

// 매진(409)은 정상 응답이므로 http_req_failed 에 넣지 않는다
http.setResponseCallback(http.expectedStatuses(200, 201, 409));

export const options = {
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    issue: { executor: 'shared-iterations', vus: VUS, iterations: USERS, maxDuration: '2m' },
  },
};

export function setup() {
  const tokens = http.post(`${BASE}/dev/tokens?count=${USERS}`);
  const coupon = http.post(`${BASE}/dev/coupons?totalQuantity=${QUANTITY}`);
  if (tokens.status !== 200 || coupon.status !== 201) {
    exec.test.abort(`준비 실패 (tokens ${tokens.status}, coupon ${coupon.status}). 서버를 loadtest 프로필로 띄웠는지 확인하세요.`);
  }
  return { tokens: tokens.json().map((u) => u.accessToken), couponId: coupon.json('couponId') };
}

export default function ({ tokens, couponId }) {
  const token = tokens[exec.scenario.iterationInTest]; // 요청마다 다른 회원
  const res = http.post(`${BASE}/api/users/me/coupons`, JSON.stringify({ couponId }), {
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    tags: { name: 'issue' },
  });
  if (res.status === 201) issued.add(1);
  else if (res.status === 409) rejected.add(1);
  else failed.add(1);
}

export function teardown({ couponId }) {
  const r = http.get(`${BASE}/dev/coupons/${couponId}/result`).json();
  const ok = r.historyCount === r.totalQuantity && r.issuedQuantity === r.totalQuantity;
  console.log(`[${r.issuer}] 쿠폰 ${couponId}: 준비 ${r.totalQuantity}장 / 기록된 수량 ${r.issuedQuantity}장 / 실제 발급 ${r.historyCount}장 → ${ok ? '정상' : '불일치!'}`);
}
