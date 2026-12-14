package com.sonchae.coupon.controller.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.http.HttpStatus;

/**
 * 쿠폰 받기 응답. coupon.issue.mode 에 따라 둘 중 하나다.
 * <ul>
 *   <li>sync: {@link MyCouponResponse} (201, 바로 저장됨)</li>
 *   <li>kafka: {@link CouponIssuePendingResponse} (202, 신청 접수. 곧 내 쿠폰 목록에 나타남)</li>
 * </ul>
 */
public sealed interface CouponIssueResponse permits MyCouponResponse, CouponIssuePendingResponse {

    /** 이 응답에 쓸 상태 코드 */
    @JsonIgnore
    HttpStatus httpStatus();
}
