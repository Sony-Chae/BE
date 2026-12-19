package com.sonchae.allergen.service;

import com.sonchae.allergen.domain.AllergenMatcher;
import com.sonchae.allergen.domain.ProductAllergen;
import com.sonchae.allergen.mapper.AllergenMapper;
import com.sonchae.allergen.mapper.dto.ProductAllergenSourceRow;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * product_allergen 전체 재계산. 키워드(allergen_keyword)나 상품 데이터를 바꾼 뒤 돌린다.
 *
 * <p>통째로 지우고 다시 채우므로 몇 번을 돌려도 결과가 같다.
 * 한 트랜잭션이라 도는 동안 다른 조회는 이전 결과를 보고, 커밋 순간 새 결과로 바뀐다 (반쯤 채운 상태가 보이지 않는다).
 *
 * <p>병렬화하지 않았다. 같은 키워드로 덤프의 상품 14,602개를 판정하는 데 파이썬 단일 스레드로 0.35초였다 (2026-12-15).
 * DB 읽기·쓰기를 합친 실제 시간은 로그로 남기고, 느리다는 측정이 나오면 그때 판정 부분만 나눈다
 * (AllergenMatcher 는 상태가 없어 나누기 쉽다).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AllergenRecalculateService {

    private static final int PAGE_SIZE = 1000;

    private final AllergenMapper allergenMapper;

    @Transactional
    public void recalculateAll() {
        long startedAt = System.currentTimeMillis();
        AllergenMatcher matcher = AllergenMatcher.from(allergenMapper.findAllKeywords());

        allergenMapper.deleteAllProductAllergens();

        long afterId = 0;
        int products = 0;
        int inserted = 0;
        List<ProductAllergenSourceRow> page;
        while (!(page = allergenMapper.findProductSources(afterId, PAGE_SIZE)).isEmpty()) {
            List<ProductAllergen> rows = new ArrayList<>();
            for (ProductAllergenSourceRow product : page) {
                rows.addAll(matcher.match(product.getId(), product.getAllergy(), product.getRawMaterials()));
            }
            if (!rows.isEmpty()) {
                inserted += allergenMapper.insertProductAllergens(rows);
            }
            products += page.size();
            afterId = page.getLast().getId();
        }

        log.info("[allergen] product_allergen 재계산 완료: 상품 {}건, 판정 {}행, {}ms",
                products, inserted, System.currentTimeMillis() - startedAt);
    }
}
