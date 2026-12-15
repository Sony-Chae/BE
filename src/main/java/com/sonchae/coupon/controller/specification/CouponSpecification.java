package com.sonchae.coupon.controller.specification;

import com.sonchae.coupon.controller.dto.request.CouponSearchRequest;
import com.sonchae.coupon.controller.dto.response.CouponResponse;
import com.sonchae.coupon.controller.dto.response.CouponStockResponse;
import com.sonchae.coupon.controller.dto.response.TodayCouponsResponse;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "쿠폰", description = "선착순 쿠폰 조회 API")
public interface CouponSpecification {

    @Operation(summary = "쿠폰 목록 조회 (홈 화면, 무한스크롤)",
            description = "발급 마감되지 않은 선착순 쿠폰을 오픈 시각이 빠른 순으로 반환합니다 (진행 중 → 곧 열릴 쿠폰).\n\n"
                    + "- status: SCHEDULED(오픈 전) / OPEN(발급 중) / SOLD_OUT(소진) / CLOSED(발급 마감). 서버 시각 기준으로 계산합니다\n"
                    + "- secondsUntilOpen: 오픈까지 남은 초. 카운트다운은 기기 시계 대신 이 값으로 계산하세요 (기기 시계가 틀려도 맞습니다). "
                    + "0 이 되면 목록을 다시 조회해 status 를 갱신합니다\n"
                    + "- 시각은 모두 한국 시간(KST)\n"
                    + "- cursor: 첫 요청은 비우고, 이후에는 직전 응답의 nextCursor 를 그대로 넘긴다\n"
                    + "- size: 1~50 (기본 10)")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "size 범위 오류, cursor 형식 오류 (COUPON400-INVALID_CURSOR)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CursorResponse<CouponResponse>> getCoupons(CouponSearchRequest request);

    @Operation(summary = "오늘의 회차 쿠폰 조회 (홈 화면)",
            description = "오늘 열리는 카테고리 쿠폰 회차(12·14·16·20시)를 오픈 시각 순으로 모두 반환합니다. 마감·소진된 회차도 포함합니다.\n\n"
                    + "- 로그인 없이 조회할 수 있습니다. 액세스 토큰을 보내면 issued 에 내가 받았는지를 담습니다\n"
                    + "- issued: 로그인하지 않았거나 토큰이 만료됐으면 null 입니다 (false 는 확실히 안 받은 것)\n"
                    + "- 카운트다운은 secondsUntilOpen / secondsUntilClose 로 화면에서 계산하고, 0 이 되면 다시 조회합니다\n"
                    + "- 관리자가 만든 특별 쿠폰(전체 상품 30%)은 포함하지 않습니다. 쿠폰 목록 조회를 쓰세요")
    @ApiResponse(responseCode = "200", description = "성공. 오늘 회차가 없으면 coupons 가 빈 배열")
    ResponseEntity<TodayCouponsResponse> getTodayCoupons(@Parameter(hidden = true) Long userId);

    @Operation(summary = "쿠폰 상세 조회", description = "상태·남은 수량·오픈까지 남은 초를 포함합니다. 마감된 쿠폰도 조회됩니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "404", description = "존재하지 않는 쿠폰 (COUPON404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CouponResponse> getCoupon(@Parameter(description = "쿠폰 id", example = "2") Long couponId);

    @Operation(summary = "쿠폰 남은 수량 조회 (폴링용)",
            description = "진행 중인 회차의 남은 수량을 2~3초마다 조회할 때 씁니다. 로그인이 필요 없습니다.\n\n"
                    + "- 수량은 서버에서 1초 캐시하므로 최대 1초 늦을 수 있습니다. status 의 오픈·마감은 제시각에 바뀝니다\n"
                    + "- status 가 SOLD_OUT 이나 CLOSED 가 되면 폴링을 멈추세요\n"
                    + "- 표시용입니다. 남은 수량이 있어도 쿠폰 받기는 소진(409)될 수 있습니다")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "404", description = "존재하지 않는 쿠폰 (COUPON404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CouponStockResponse> getCouponStock(@Parameter(description = "쿠폰 id", example = "26") Long couponId);
}
