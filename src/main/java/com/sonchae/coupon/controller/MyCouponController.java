package com.sonchae.coupon.controller;

import com.sonchae.coupon.controller.dto.request.CouponIssueRequest;
import com.sonchae.coupon.controller.dto.request.MyCouponListRequest;
import com.sonchae.coupon.controller.dto.response.CouponIssueResponse;
import com.sonchae.coupon.controller.dto.response.MyCouponResponse;
import com.sonchae.coupon.controller.specification.MyCouponSpecification;
import com.sonchae.coupon.service.CouponIssueService;
import com.sonchae.coupon.service.CouponService;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/coupons")
@RequiredArgsConstructor
public class MyCouponController implements MyCouponSpecification {

    private final CouponIssueService couponIssueService;
    private final CouponService couponService;

    @PostMapping
    public ResponseEntity<CouponIssueResponse> issueCoupon(@LoginUser Long userId,
                                                           @Valid @RequestBody CouponIssueRequest request) {
        CouponIssueResponse response = couponIssueService.issue(userId, request.couponId());
        return ResponseEntity
                .status(response.httpStatus())
                .body(response);

        //return ResponseEntity.ok(couponService.getMyCoupons(userId, request));
        //내부적으로 ResponseEntity.status(HttpStatus.OK).body(response) 와 완전히 같음
        // 직접 상태코드 동적 처리해주며 바디값을 줄뿐임 !
    }

    @GetMapping
    public ResponseEntity<CursorResponse<MyCouponResponse>> getMyCoupons(
            @LoginUser Long userId,
            @ParameterObject @Valid @ModelAttribute MyCouponListRequest request) {
        return ResponseEntity.ok(couponService.getMyCoupons(userId, request));
    }
}
