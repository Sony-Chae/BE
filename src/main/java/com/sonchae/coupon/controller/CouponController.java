package com.sonchae.coupon.controller;

import com.sonchae.coupon.controller.dto.request.CouponSearchRequest;
import com.sonchae.coupon.controller.dto.response.CouponResponse;
import com.sonchae.coupon.controller.dto.response.TodayCouponsResponse;
import com.sonchae.coupon.controller.specification.CouponSpecification;
import com.sonchae.coupon.service.CouponService;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController implements CouponSpecification {

    private final CouponService couponService;

    @GetMapping
    public ResponseEntity<CursorResponse<CouponResponse>> getCoupons(
            @ParameterObject @Valid @ModelAttribute CouponSearchRequest request) {
        return ResponseEntity.ok(couponService.getCoupons(request));
    }

    @GetMapping("/today")
    public ResponseEntity<TodayCouponsResponse> getTodayCoupons(@LoginUser Long userId) {
        return ResponseEntity.ok(couponService.getTodayCoupons(userId));
    }

    @GetMapping("/{couponId}")
    public ResponseEntity<CouponResponse> getCoupon(@PathVariable Long couponId) {
        return ResponseEntity.ok(couponService.getCoupon(couponId));
    }
}
