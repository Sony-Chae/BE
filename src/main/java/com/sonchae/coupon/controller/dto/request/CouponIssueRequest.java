package com.sonchae.coupon.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "쿠폰 받기 요청")
public record CouponIssueRequest(
        @Schema(description = "받을 쿠폰 id", example = "2")
        @NotNull(message = "couponId 는 필수입니다.")
        Long couponId
) {}
