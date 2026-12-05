package com.sonchae.product.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 할인 로테이션 설정 (application.yml product.discount).
 *
 * @param enabled    false 면 스케줄러가 돌지 않는다 (기존 할인은 그대로 남음)
 * @param size       회차당 할인 상품 수
 * @param periodDays 회차 길이 (일)
 * @param minRate    최소 할인율 (%)
 * @param maxRate    최대 할인율 (%, 포함)
 */
@ConfigurationProperties(prefix = "product.discount")
public record ProductDiscountProperties(boolean enabled, int size, int periodDays, int minRate, int maxRate) {
}
