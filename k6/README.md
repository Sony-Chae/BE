# k6 부하 테스트 스크립트 위치

단계별 스크립트를 여기에 둡니다. (예: `stage1-db-lock.js`, `stage2-redis-lua.js`, `stage3-kafka.js`)

## 인증 토큰 준비

서버를 `loadtest` 프로필로 띄우면 `/dev/tokens` 로 더미 회원 토큰을 한 번에 받을 수 있습니다.
(액세스 토큰 유효기간 6시간이라 테스트 도중 만료되지 않습니다.)

```bash
./gradlew bootRun --args='--spring.profiles.active=loadtest'
```

```js
import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';

// setup() 은 테스트 시작 전 한 번만 실행되고, 반환값이 모든 VU 에 전달된다
export function setup() {
  const res = http.post(`${BASE}/dev/tokens?count=10000`);
  check(res, { 'tokens issued': (r) => r.status === 200 });
  return { users: res.json() }; // [{ userId, accessToken }, ...]
}

export default function (data) {
  // 반복마다 다른 회원으로 요청 → 중복 참여 검증(UNIQUE, SISMEMBER)이 실제로 동작
  const user = data.users[(__VU * 1000 + __ITER) % data.users.length];
  const res = http.post(`${BASE}/api/coupons/1/issue`, null, {
    headers: { Authorization: `Bearer ${user.accessToken}` },
  });
  check(res, {
    'not 401': (r) => r.status !== 401, // 401 이 보이면 토큰 문제 (측정 대상 아님)
  });
}
```

- 회원 수(`count`)는 쿠폰 수량보다 크게 잡아야 매진·중복 차단 구간까지 측정됩니다. (최대 50,000)
- 같은 회원이 여러 번 요청하는 시나리오(중복 참여)는 인덱스를 고정해서 만듭니다.
