package com.sonchae.coupon.controller.dto.request;

import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.coupon.domain.Coupon;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "선착순 쿠폰 생성 요청. 시각은 모두 한국 시간(KST), 형식 yyyy-MM-ddTHH:mm:ss")
public record CouponCreateRequest(
        @Schema(description = "쿠폰 이름", example = "12시 선착순 3,000원 할인")
        @NotBlank(message = "name 은 필수입니다.")
        @Size(max = 100, message = "name 은 100자 이하로 입력해주세요.")
        String name,

        @Schema(description = "발급 수량 (선착순 N장)", example = "100")
        @NotNull(message = "totalQuantity 는 필수입니다.")
        @Min(value = 1, message = "totalQuantity 는 1 이상이어야 합니다.")
        @Max(value = 1_000_000, message = "totalQuantity 는 1,000,000 이하여야 합니다.")
        Integer totalQuantity,

        @Schema(description = "발급 시작 시각 (KST). 과거면 만들자마자 열린다", example = "2026-12-08T12:00:00")
        @NotNull(message = "opensAt 은 필수입니다.")
        LocalDateTime opensAt,

        @Schema(description = "만료 시각 (KST). 이 시각부터 발급·사용 불가. opensAt 보다 뒤여야 한다", example = "2026-12-15T23:59:59")
        @NotNull(message = "expiresAt 은 필수입니다.")
        LocalDateTime expiresAt,

        @Schema(description = "할인 방식. FIXED = 정액(원), PERCENTAGE = 정률(%)", example = "FIXED")
        @NotNull(message = "discountType 은 필수입니다.")
        DiscountType discountType,

        @Schema(description = "할인 값. FIXED 면 원 단위 정수, PERCENTAGE 면 0 초과 100 이하 (소수 둘째 자리까지)", example = "3000")
        @NotNull(message = "discountValue 는 필수입니다.")
        @Positive(message = "discountValue 는 0 보다 커야 합니다.")
        @Digits(integer = 10, fraction = 2, message = "discountValue 는 정수 10자리, 소수 2자리까지 가능합니다.")
        BigDecimal discountValue,

        @Schema(description = "최소 주문 금액 (원). 없으면 비워 둔다", example = "15000")
        @PositiveOrZero(message = "minOrderAmount 는 0 이상이어야 합니다.")
        Long minOrderAmount,

        @Schema(description = "최대 할인 금액 (원). PERCENTAGE 에서만 지정할 수 있다", example = "5000")
        @Positive(message = "maxDiscountAmount 는 0 보다 커야 합니다.")
        Long maxDiscountAmount
) {
    public Coupon toCoupon(LocalDateTime now) {
        return Coupon.create(name, totalQuantity, opensAt, expiresAt,
                discountType, discountValue, minOrderAmount, maxDiscountAmount, now);
    }
}
