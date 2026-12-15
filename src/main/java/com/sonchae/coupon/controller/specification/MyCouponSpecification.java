package com.sonchae.coupon.controller.specification;

import com.sonchae.coupon.controller.dto.request.CouponIssueRequest;
import com.sonchae.coupon.controller.dto.request.MyCouponListRequest;
import com.sonchae.coupon.controller.dto.response.CouponIssuePendingResponse;
import com.sonchae.coupon.controller.dto.response.CouponIssueResponse;
import com.sonchae.coupon.controller.dto.response.MyCouponResponse;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "내 쿠폰", description = "선착순 쿠폰 받기, 내 쿠폰 목록 API (인증 필요)")
public interface MyCouponSpecification {

    @Operation(summary = "쿠폰 받기 (선착순)", description = """
            오픈된 쿠폰을 선착순으로 1인 1매 받습니다.

            - 기본(sync): 바로 저장하고 201 + 받은 쿠폰
            - 서버가 Kafka 모드(coupon.issue.mode=kafka)면 신청만 접수하고 202 + PENDING.
              자리는 확보된 상태이고, 저장되면 내 쿠폰 목록에 나타납니다 (보통 1초 이내)""")
    @ApiResponse(responseCode = "201", description = "발급 성공 (sync)",
            content = @Content(schema = @Schema(implementation = MyCouponResponse.class)))
    @ApiResponse(responseCode = "202", description = "발급 신청 접수 (kafka)",
            content = @Content(schema = @Schema(implementation = CouponIssuePendingResponse.class)))
    @ApiResponse(responseCode = "400", description = "요청 값 오류",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 쿠폰 (COUPON404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "오픈 전 (COUPON409-NOT_OPEN), 발급 마감 (COUPON409-CLOSED), "
            + "소진 (COUPON409-SOLD_OUT), 이미 받음 (COUPON409-ALREADY_ISSUED)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "발급 신청을 Kafka 로 보내지 못함 (COUPON503-ISSUE_UNAVAILABLE). 자리는 되돌려지니 다시 시도",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CouponIssueResponse> issueCoupon(@Parameter(hidden = true) Long userId, CouponIssueRequest request);

    @Operation(summary = "내 쿠폰 목록 (무한스크롤)", description = """
            내가 받은 쿠폰을 받은 순서 최신순으로 돌려줍니다.

            - status: AVAILABLE(사용 가능) | USED(주문에 쓰임) | EXPIRED(사용 기한 지남, 받은 시각 + 7일). 비우면 전체
            - 결제 화면에서 쓸 쿠폰을 고를 때는 status=AVAILABLE
            - 주문을 취소하면 그 쿠폰은 다시 AVAILABLE 로 돌아옵니다 (사용 기한 전이면)
            - 다음 페이지는 응답의 nextCursor 를 cursor 로 넘깁니다""")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "400", description = "요청 값 오류 (size 범위, status 값), cursor 오류 (COUPON400-INVALID_CURSOR)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CursorResponse<MyCouponResponse>> getMyCoupons(@Parameter(hidden = true) Long userId,
                                                                  MyCouponListRequest request);
}
