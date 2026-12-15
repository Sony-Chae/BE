package com.sonchae.product.service;

import com.sonchae.product.controller.dto.response.BestSellersResponse;
import com.sonchae.product.mapper.ProductMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 최근 3일 많이 팔린 상품. 1분마다 결제 완료 주문을 다시 집계해 서버 메모리에 두고, 조회는 그 결과만 읽는다.
 *
 * 결제할 때마다 판매량을 더하지 않고 매번 주문에서 다시 계산한다. 그래서 취소된 주문은 다음 계산 때 저절로 빠진다.
 * 서버가 여러 대면 각자 계산한다. 같은 DB 를 보므로 서버끼리 최대 1분만 어긋난다.
 */
@Service
@RequiredArgsConstructor
public class BestSellerService {

    static final int TOP_N = 10;
    static final int WINDOW_DAYS = 3;

    private final ProductMapper productMapper;
    private final Clock clock;
    private volatile BestSellersResponse bestSellers = BestSellersResponse.of(List.of(), null);

    /** 스케줄러가 1분마다 호출한다. 실패하면 예외가 나가고 직전 순위가 그대로 남는다 */
    public void refresh() {
        LocalDateTime now = LocalDateTime.now(clock);
        bestSellers = BestSellersResponse.of(productMapper.findBestSellers(now.minusDays(WINDOW_DAYS), TOP_N), now);
    }

    public BestSellersResponse getBestSellers() {
        return bestSellers;
    }
}
