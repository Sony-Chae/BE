package com.sonchae.coupon.service;

import com.sonchae.category.domain.Category;
import com.sonchae.category.mapper.CategoryMapper;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * 매일 회차 쿠폰을 만든다. 12·14·16·20시(설정값)에 열리는 대분류 전용 3천원 할인 쿠폰 (Coupon.createDaily).
 *
 * 오픈·마감은 스케줄러가 시각마다 바꾸지 않는다. 미리 opens_at·closes_at 을 넣어 두면 Coupon.status(now) 가 계산한다.
 * 그래서 스케줄러가 늦게 돌거나 서버가 재시작돼도 오픈·마감 시각은 정확하다.
 *
 * 회차마다 따로 INSERT 하고 트랜잭션으로 묶지 않는다: 이미 있는 회차(uk_coupon_opens_category)는 건너뛰고 나머지만 만든다.
 * 서버가 여러 대여도 같은 회차는 유니크 키에 걸려 한 번만 만들어진다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponDailyService {

    private final CouponMapper couponMapper;
    private final CategoryMapper categoryMapper;
    private final CouponDailyProperties properties;
    private final Clock clock;

    /** 오늘 회차 중 아직 마감 전이고 없는 것을 만든다. 새로 만든 수를 돌려준다 */
    public int createTodayCoupons() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        List<Integer> hours = properties.openHours();

        int created = 0;
        for (int slot = 0; slot < hours.size(); slot++) {
            LocalDateTime opensAt = today.atTime(hours.get(slot), 0);
            LocalDateTime closesAt = slot + 1 < hours.size()
                    ? today.atTime(hours.get(slot + 1), 0)
                    : today.plusDays(1).atStartOfDay();
            if (!now.isBefore(closesAt)) continue; // 오후에 서버를 켰으면 이미 끝난 회차는 만들지 않는다

            Category category = findTopCategory(categoryIdFor(today, slot));
            Coupon coupon = Coupon.createDaily(name(hours.get(slot), category), category.getId(),
                    properties.quantity(), opensAt, closesAt, now);
            if (insertIfAbsent(coupon)) created++;
        }
        return created;
    }

    /**
     * 날짜와 회차 순번으로 대분류를 고른다. 하루 회차 수만큼씩 밀리며 돌아가므로 날마다 다른 카테고리가 나온다.
     * 같은 날 같은 회차는 항상 같은 값이라, 다시 돌려도 같은 (opens_at, category_id) 가 나와 유니크 키에 걸린다.
     */
    Long categoryIdFor(LocalDate date, int slot) {
        List<Long> ids = properties.categoryIds();
        long index = date.toEpochDay() * properties.openHours().size() + slot;
        return ids.get((int) Math.floorMod(index, (long) ids.size()));
    }

    private Category findTopCategory(Long categoryId) {
        Category category = categoryMapper.findById(categoryId)
                .orElseThrow(() -> new IllegalStateException("coupon.daily.category-ids 에 없는 카테고리: " + categoryId));
        if (category.getDepth() != 1)
            throw new IllegalStateException("coupon.daily.category-ids 는 대분류여야 합니다: " + categoryId);
        return category;
    }

    private boolean insertIfAbsent(Coupon coupon) {
        try {
            couponMapper.insert(coupon);
            log.info("매일 회차 쿠폰 생성: {} (opensAt={}, closesAt={})",
                    coupon.getName(), coupon.getOpensAt(), coupon.getClosesAt());
            return true;
        } catch (DuplicateKeyException e) {
            return false; // 이미 만든 회차 (재시작, 다른 서버)
        }
    }

    private static String name(int hour, Category category) {
        return hour + "시 " + category.getName() + " 할인 쿠폰";
    }
}
