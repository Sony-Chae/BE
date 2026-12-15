package com.sonchae.coupon.service;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 매일 회차 쿠폰 설정 (application.yml coupon.daily).
 *
 * @param enabled     false 면 스케줄러가 돌지 않는다 (이미 만든 회차는 그대로 남음)
 * @param openHours   회차 오픈 시각 (시, KST, 오름차순). 각 회차는 다음 회차 오픈 시각에, 마지막 회차는 자정에 마감된다
 * @param quantity    회차당 발급 수량
 * @param categoryIds 회차에 돌아가며 붙일 대분류 id. 날짜와 회차 순번으로 정해진다 (CouponDailyService.categoryIdFor)
 */
@ConfigurationProperties(prefix = "coupon.daily")
public record CouponDailyProperties(boolean enabled, List<Integer> openHours, int quantity, List<Long> categoryIds) {

    public CouponDailyProperties {
        if (openHours == null || openHours.isEmpty())
            throw new IllegalArgumentException("coupon.daily.open-hours 가 비어 있습니다");
        for (int i = 0; i < openHours.size(); i++) {
            int hour = openHours.get(i);
            if (hour < 0 || hour > 23)
                throw new IllegalArgumentException("coupon.daily.open-hours 는 0~23 이어야 합니다: " + hour);
            if (i > 0 && openHours.get(i - 1) >= hour)
                throw new IllegalArgumentException("coupon.daily.open-hours 는 오름차순이어야 합니다: " + openHours);
        }
        if (quantity < 1)
            throw new IllegalArgumentException("coupon.daily.quantity 는 1 이상이어야 합니다: " + quantity);
        if (categoryIds == null || categoryIds.isEmpty())
            throw new IllegalArgumentException("coupon.daily.category-ids 가 비어 있습니다");
        openHours = List.copyOf(openHours);
        categoryIds = List.copyOf(categoryIds);
    }
}
