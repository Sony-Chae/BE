package com.sonchae.product.service;

import com.sonchae.product.domain.ProductDiscount;
import com.sonchae.product.mapper.ProductDiscountMapper;
import com.sonchae.product.mapper.dto.ProductPriceRow;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductDiscountService {

    private final ProductDiscountMapper productDiscountMapper;
    private final ProductDiscountProperties properties;

    /**
     * 회차가 끝났으면 할인 상품을 교체한다. 아직이면 아무것도 안 한다.
     * 후보 조회 → 전체 삭제 → 새 회차 삽입을 한 트랜잭션으로 묶어, 조회 쪽에서 할인 0건인 순간이 보이지 않게 한다.
     *
     * @return 새로 할인된 상품 수. 교체하지 않았으면 0
     */
    @Transactional
    public int rotateIfDue() {
        if (!productDiscountMapper.isRotationDue(properties.periodDays())) {
            return 0;
        }
        List<ProductPriceRow> candidates = productDiscountMapper.findRotationCandidates(properties.size());
        List<ProductDiscount> discounts = candidates.stream()
                .map(c -> ProductDiscount.create(c.getId(), c.getPrice(), randomRate()))
                .toList();

        productDiscountMapper.deleteAll();
        if (!discounts.isEmpty()) {
            productDiscountMapper.insertAll(discounts);
        }
        log.info("상품 할인 회차 교체: {}개 ({}~{}%)", discounts.size(), properties.minRate(), properties.maxRate());
        return discounts.size();
    }

    private int randomRate() {
        return ThreadLocalRandom.current().nextInt(properties.minRate(), properties.maxRate() + 1);
    }
}
