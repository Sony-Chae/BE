package com.sonchae.global.config;

import com.sonchae.coupon.service.CouponDailyProperties;
import com.sonchae.product.service.ProductDiscountProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({ProductDiscountProperties.class, CouponDailyProperties.class})
public class SchedulingConfig {
}
