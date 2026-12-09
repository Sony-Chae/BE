// 선착순 쿠폰 받기 (오픈 순간 몰림): 회원 1,000명이 동시에 한 번씩 100장짜리 쿠폰을 요청한다.
// coupon-issue.js 와 요청·결과 확인은 같고, 200명씩이 아니라 전원이 한꺼번에 보내는 것만 다르다.
// 실행: k6 run k6/coupon-issue-1000.js   (전원이 받게 하려면 -e QUANTITY=1000)
import { options as base } from './coupon-issue.js';

export { default, setup, teardown } from './coupon-issue.js';

export const options = {
  summaryTrendStats: base.summaryTrendStats,
  scenarios: {
    issue: { executor: 'per-vu-iterations', vus: Number(__ENV.USERS || 1000), iterations: 1, maxDuration: '2m' },
  },
};
