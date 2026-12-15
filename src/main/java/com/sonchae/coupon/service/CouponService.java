package com.sonchae.coupon.service;

import com.sonchae.category.domain.Category;
import com.sonchae.category.mapper.CategoryMapper;
import com.sonchae.coupon.controller.dto.request.CouponCreateRequest;
import com.sonchae.coupon.controller.dto.request.CouponSearchRequest;
import com.sonchae.coupon.controller.dto.request.MyCouponListRequest;
import com.sonchae.coupon.controller.dto.response.CouponResponse;
import com.sonchae.coupon.controller.dto.response.MyCouponResponse;
import com.sonchae.coupon.controller.dto.response.TodayCouponResponse;
import com.sonchae.coupon.controller.dto.response.TodayCouponsResponse;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.coupon.mapper.dto.CouponCursor;
import com.sonchae.coupon.mapper.dto.MyCouponCursor;
import com.sonchae.coupon.mapper.dto.MyCouponRow;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 선착순 쿠폰 생성·조회, 내 쿠폰 목록. 발급은 CouponIssueService 가 맡는다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CouponService {

    private final CouponMapper couponMapper;
    private final CategoryMapper categoryMapper;
    private final Clock clock;

    @Transactional
    public CouponResponse create(CouponCreateRequest request) {
        LocalDateTime now = LocalDateTime.now(clock);
        Coupon coupon = request.toCoupon(now);
        couponMapper.insert(coupon);
        return CouponResponse.of(findCoupon(coupon.getId()), now);
    }

    /** 홈 화면용: 마감 안 된 쿠폰을 오픈 시각 순으로. size + 1 건을 조회해 다음 페이지 여부를 판단한다. */
    public CursorResponse<CouponResponse> getCoupons(CouponSearchRequest request) {
        LocalDateTime now = LocalDateTime.now(clock);
        CouponCursor cursor = request.cursor() == null ? null : CouponCursor.decode(request.cursor());

        List<Coupon> rows = couponMapper.findAllNotClosed(now, cursor, request.size() + 1);
        boolean hasNext = rows.size() > request.size();
        List<Coupon> page = hasNext ? rows.subList(0, request.size()) : rows;

        String nextCursor = hasNext ? CouponCursor.from(page.getLast()).encode() : null;
        return CursorResponse.of(page.stream().map(coupon -> CouponResponse.of(coupon, now)).toList(), nextCursor);
    }

    /**
     * 오늘 열리는 회차 쿠폰 전부 (마감된 회차 포함).
     *
     * @param userId 로그인하지 않았으면 null. 그때 issued 도 null 이다
     */
    public TodayCouponsResponse getTodayCoupons(Long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        List<Coupon> coupons = couponMapper.findDailyCoupons(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        if (coupons.isEmpty()) return TodayCouponsResponse.from(List.of());

        Map<Long, String> categoryNames = categoryMapper.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));
        Set<Long> issuedIds = userId == null ? Set.of()
                : new HashSet<>(couponMapper.findIssuedCouponIds(userId, coupons.stream().map(Coupon::getId).toList()));

        return TodayCouponsResponse.from(coupons.stream()
                .map(coupon -> TodayCouponResponse.of(coupon, categoryNames.get(coupon.getCategoryId()),
                        userId == null ? null : issuedIds.contains(coupon.getId()), now))
                .toList());
    }

    /** 내가 받은 쿠폰 (받은 순서 최신순). 결제 화면은 status=AVAILABLE 로 부른다 */
    public CursorResponse<MyCouponResponse> getMyCoupons(Long userId, MyCouponListRequest request) {
        LocalDateTime now = LocalDateTime.now(clock);
        MyCouponCursor cursor = request.cursor() == null ? null : MyCouponCursor.decode(request.cursor());

        List<MyCouponRow> rows = couponMapper.findMyCoupons(userId, request.status(), now, cursor, request.size() + 1);
        boolean hasNext = rows.size() > request.size();
        List<MyCouponRow> page = hasNext ? rows.subList(0, request.size()) : rows;

        String nextCursor = hasNext ? MyCouponCursor.from(page.getLast()).encode() : null;
        return CursorResponse.of(page.stream().map(row -> MyCouponResponse.of(row, now)).toList(), nextCursor);
    }

    public CouponResponse getCoupon(Long couponId) {
        return CouponResponse.of(findCoupon(couponId), LocalDateTime.now(clock));
    }

    private Coupon findCoupon(Long couponId) {
        return couponMapper.findById(couponId)
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));
    }
}
