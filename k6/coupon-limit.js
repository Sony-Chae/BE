// 한계 찾기: 상품 조회를 30초 동안 일정하게 보내면서, 10~20초 구간에만 쿠폰 요청을 초당 RATE 개 몰아넣는다.
// 쿠폰이 몰릴 때 상관없는 API(상품 조회)까지 느려지는지 본다. 응답이 늦어도 다음 요청은 계속 들어온다 (실제 사용자처럼).
// 실행: k6 run -e RATE=1000 k6/coupon-limit.js   (RATE 를 2000, 3000 ... 으로 올려 가며 비교)
import http from 'k6/http';
import { sleep } from 'k6';
import exec from 'k6/execution';
import { Counter, Trend } from 'k6/metrics';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const RATE = Number(__ENV.RATE || 1000);
const QUANTITY = Number(__ENV.QUANTITY || 100);
const PRODUCT_RATE = 50;
const MAX_VUS = 3000;      // 동시에 응답을 기다릴 수 있는 쿠폰 요청 수. 넘치면 못 보낸 요청으로 센다
const USERS = QUANTITY * 3; // 첫 QUANTITY 장은 서로 다른 회원이 받고, 매진 뒤에는 회원을 돌려쓴다

const product = {
  before: new Trend('product_before', true),
  during: new Trend('product_during', true),
  after: new Trend('product_after', true),
};
const productError = new Counter('product_error');
const coupon = new Trend('coupon_duration', true);
const couponError = new Counter('coupon_error');

export const options = {
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    product: {
      executor: 'constant-arrival-rate', exec: 'readProduct',
      rate: PRODUCT_RATE, duration: '30s', preAllocatedVUs: 50, maxVUs: 500,
    },
    coupon: {
      executor: 'constant-arrival-rate', exec: 'issueCoupon', startTime: '10s',
      rate: RATE, duration: '10s', preAllocatedVUs: MAX_VUS, maxVUs: MAX_VUS,
    },
  },
};

export function setup() {
  const tokens = http.post(`${BASE}/dev/tokens?count=${USERS}`);
  const created = http.post(`${BASE}/dev/coupons?totalQuantity=${QUANTITY}`);
  if (tokens.status !== 200 || created.status !== 201) {
    exec.test.abort(`준비 실패 (tokens ${tokens.status}, coupon ${created.status}). 서버를 loadtest 프로필로 띄웠는지 확인하세요.`);
  }
  return { tokens: tokens.json().map((u) => u.accessToken), couponId: created.json('couponId') };
}

export function readProduct() {
  const elapsed = Date.now() - exec.scenario.startTime;
  const phase = elapsed < 10000 ? 'before' : elapsed < 20000 ? 'during' : 'after';
  const res = http.get(`${BASE}/api/products?size=20`, { responseType: 'none' });
  product[phase].add(res.timings.duration);
  if (res.status !== 200) productError.add(1);
}

export function issueCoupon({ tokens, couponId }) {
  const res = http.post(`${BASE}/api/users/me/coupons`, JSON.stringify({ couponId }), {
    headers: { Authorization: `Bearer ${tokens[exec.scenario.iterationInTest % tokens.length]}`, 'Content-Type': 'application/json' },
    responseType: 'none',
  });
  coupon.add(res.timings.duration);
  // 201 발급(sync), 202 발급 신청 접수(kafka), 409 매진·중복. 나머지는 실패
  if (res.status !== 201 && res.status !== 202 && res.status !== 409) couponError.add(1);
}

export function teardown({ couponId }) {
  const result = () => http.get(`${BASE}/dev/coupons/${couponId}/result`).json();
  let r = result();
  // kafka 모드는 202 로 응답한 뒤 컨슈머가 저장한다. Redis 를 통과한 수만큼 저장될 때까지 기다린다 (최대 60초)
  const kafka = r.issuer.includes('Kafka');
  const started = Date.now();
  while (kafka && r.historyCount < r.gateIssuedCount && Date.now() - started < 60000) {
    sleep(0.5);
    r = result();
  }
  const gate = r.gateIssuedCount === null ? '-' : r.gateIssuedCount;
  console.log(`[${r.issuer}] 준비 ${r.totalQuantity}장 / Redis 통과 ${gate}장 / 기록된 수량 ${r.issuedQuantity}장 / 실제 발급 ${r.historyCount}장`);
  if (kafka) {
    const waited = ((Date.now() - started) / 1000).toFixed(1);
    console.log(r.historyCount < r.gateIssuedCount
      ? `저장이 60초 안에 끝나지 않음. Grafana 의 lag·DLT 패널을 확인하세요`
      : `저장 완료 (결과 확인 때 ${waited}초 더 기다림. 신청→저장 시간은 Grafana '신청부터 저장까지' 패널)`);
  }
}

export function handleSummary({ metrics }) {
  const count = (name) => (metrics[name] ? metrics[name].values.count : 0);
  const line = (name) => {
    const v = metrics[name] && metrics[name].values;
    return v ? `보통 ${Math.round(v.med)}ms / p95 ${Math.round(v['p(95)'])}ms / p99 ${Math.round(v['p(99)'])}ms` : '없음';
  };
  return {
    stdout: `
쿠폰 요청 초당 ${RATE}개
  상품 조회 (평소)     ${line('product_before')}
  상품 조회 (쿠폰 몰림) ${line('product_during')}
  상품 조회 (끝난 뒤)   ${line('product_after')}
  쿠폰 받기            ${line('coupon_duration')}
  동시에 응답을 기다린 요청 최대 ${metrics.vus ? metrics.vus.values.max : 0}개 (상품 조회 포함, 1초마다 잼)
  실패: 상품 ${count('product_error')}건, 쿠폰 ${count('coupon_error')}건 / 서버가 밀려 못 보낸 요청 ${count('dropped_iterations')}건
`,
  };
}
