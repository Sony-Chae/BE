package com.sonchae.coupon.service.gate;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.global.config.ClockConfig;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * 쿠폰별 발급 현황. key = coupon:gate:{couponId} (HASH), field = total, issued, opensAt, expiresAt(epoch ms, 없으면 0), u:{userId}.
 * 확인과 +1 사이에 다른 요청이 끼어들지 못하게 Lua 스크립트로 한 번에 실행한다.
 */
@Component
@RequiredArgsConstructor
public class CouponGateStore {

    private static final Duration TTL = Duration.ofDays(1); // 지나면 다음 요청이 DB 기준으로 다시 채운다
    private static final String KEY_PREFIX = "coupon:gate:";
    private static final RedisScript<String> ENTER = script("enter", String.class);
    private static final RedisScript<Long> LEAVE = script("leave", Long.class);
    private static final RedisScript<Long> LOAD = script("load", Long.class);

    private final StringRedisTemplate redisTemplate;

    public CouponGateResult enter(Long couponId, Long userId, LocalDateTime now) {
        return CouponGateResult.valueOf(
                redisTemplate.execute(ENTER, key(couponId), userId.toString(), epochMillis(now)));
    }

    /** 잡아둔 자리를 돌려준다. */
    public void leave(Long couponId, Long userId) {
        redisTemplate.execute(LEAVE, key(couponId), userId.toString());
    }

    /** 이미 채워져 있으면 덮어쓰지 않는다 (먼저 채운 뒤 들어온 회원이 지워지지 않게). */
    public void load(Coupon coupon, List<Long> issuedUserIds) {
        List<String> args = new ArrayList<>(List.of(
                String.valueOf(TTL.toMillis()),
                coupon.getTotalQuantity().toString(),
                epochMillis(coupon.getOpensAt()),
                coupon.getExpiresAt() == null ? "0" : epochMillis(coupon.getExpiresAt())));
        issuedUserIds.forEach(id -> args.add(id.toString()));
        redisTemplate.execute(LOAD, key(coupon.getId()), args.toArray());
    }

    /** 관문을 통과한 수. 아직 적재 전이면 null */
    public Integer issuedCount(Long couponId) {
        Object issued = redisTemplate.opsForHash().get(KEY_PREFIX + couponId, "issued");
        return issued == null ? null : Integer.valueOf(issued.toString());
    }

    public void evict(Long couponId) {
        redisTemplate.delete(KEY_PREFIX + couponId);
    }

    private static List<String> key(Long couponId) {
        return List.of(KEY_PREFIX + couponId);
    }

    private static String epochMillis(LocalDateTime kst) {
        return String.valueOf(kst.atZone(ClockConfig.KST).toInstant().toEpochMilli());
    }

    private static <T> RedisScript<T> script(String name, Class<T> resultType) {
        return RedisScript.of(new ClassPathResource("redis/coupon-" + name + ".lua"), resultType);
    }
}
