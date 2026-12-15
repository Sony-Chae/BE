package com.sonchae.coupon.mapper;

import com.sonchae.coupon.constants.MyCouponStatus;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.domain.OwnedCoupon;
import com.sonchae.coupon.mapper.dto.CouponCursor;
import com.sonchae.coupon.mapper.dto.MyCouponCursor;
import com.sonchae.coupon.mapper.dto.MyCouponRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CouponMapper {

    void insert(Coupon coupon);

    Optional<Coupon> findById(@Param("id") Long id);

    /** 마감 안 된 쿠폰을 오픈 시각 순으로 (홈 화면). limit 은 size + 1 */
    List<Coupon> findAllNotClosed(@Param("now") LocalDateTime now,
                                   @Param("cursor") CouponCursor cursor,
                                   @Param("limit") int limit);

    /** from 이상 to 미만에 열리는 카테고리 쿠폰(매일 회차)을 오픈 시각 순으로. 마감된 것도 포함 */
    List<Coupon> findDailyCoupons(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** couponIds 중 이 회원이 받은 쿠폰 id. couponIds 는 비어 있으면 안 된다 */
    List<Long> findIssuedCouponIds(@Param("userId") Long userId, @Param("couponIds") List<Long> couponIds);

    /** 내가 받은 쿠폰을 받은 순서 최신순으로. status 가 null 이면 전체, limit 은 size + 1 */
    List<MyCouponRow> findMyCoupons(@Param("userId") Long userId,
                                    @Param("status") MyCouponStatus status,
                                    @Param("now") LocalDateTime now,
                                    @Param("cursor") MyCouponCursor cursor,
                                    @Param("limit") int limit);

    // ===== 사용 (CouponUsageService 가 사용) =====

    /** 안 썼고 사용 기한이 남은 내 쿠폰을 기한이 빠른 순으로 */
    List<OwnedCoupon> findUsableCoupons(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    /** 남의 쿠폰을 읽지 못하게 userId 를 조건에 함께 둔다 */
    Optional<OwnedCoupon> findOwnedCoupon(@Param("userId") Long userId, @Param("couponHistoryId") Long couponHistoryId);

    /** 안 쓴 쿠폰이거나 이미 이 주문에 쓴 쿠폰일 때만 1. 0 이면 다른 주문이 먼저 썼다 */
    int markUsed(@Param("couponHistoryId") Long couponHistoryId, @Param("orderId") Long orderId);

    int releaseByOrderId(@Param("orderId") Long orderId);

    // ===== 발급 (CouponIssuer 가 사용) =====

    /** 애플리케이션이 계산한 값으로 덮어쓴다. findByIdForUpdate 로 잠근 뒤에만 안전하다 */
    int updateIssuedQuantity(@Param("id") Long id, @Param("issuedQuantity") int issuedQuantity);

    Optional<Coupon> findByIdForUpdate(@Param("id") Long id);

    int increaseIssuedQuantityIfAvailable(@Param("id") Long id);

    int insertHistory(CouponHistory history);

    // ===== Kafka 모드 배치 저장 (CouponIssueBatchService 가 사용) =====

    /** 여러 명을 INSERT 한 번으로. 이미 받은 회원(uk_coupon_user)은 건너뛰고, 실제로 들어간 행 수를 돌려준다 */
    int insertHistoriesIgnoringDuplicates(@Param("histories") List<CouponHistory> histories);

    /** 배치로 저장한 수만큼 한 번에 올린다. findByIdForUpdate 로 잠그고 남은 수량을 확인한 뒤에만 부른다 */
    int increaseIssuedQuantity(@Param("id") Long id, @Param("count") int count);

    /** 이미 받은 회원 (Redis 관문을 채울 때 사용) */
    List<Long> findIssuedUserIds(@Param("couponId") Long couponId);

    /** loadtest 프로필 전용: 실제 발급 건수 */
    int countHistory(@Param("couponId") Long couponId);
}
