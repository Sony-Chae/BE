package com.sonchae.coupon.controller;

import com.sonchae.coupon.controller.dto.response.CouponResponse;
import com.sonchae.coupon.controller.dto.response.DevCouponResultResponse;
import com.sonchae.coupon.controller.specification.DevCouponSpecification;
import com.sonchae.coupon.service.DevCouponService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** loadtest 프로필에서만 빈이 생성된다. 다른 프로필에서는 /dev/** 가 404. */
@Profile("loadtest")
@RestController
@RequestMapping("/dev/coupons")
@RequiredArgsConstructor
public class DevCouponController implements DevCouponSpecification {

    private final DevCouponService devCouponService;

    @PostMapping
    public ResponseEntity<CouponResponse> createCoupon(@RequestParam(defaultValue = "100") int totalQuantity) {
        return ResponseEntity.status(HttpStatus.CREATED).body(devCouponService.create(totalQuantity));
    }

    @GetMapping("/{couponId}/result")
    public ResponseEntity<DevCouponResultResponse> getResult(@PathVariable Long couponId) {
        return ResponseEntity.ok(devCouponService.getResult(couponId));
    }
}
