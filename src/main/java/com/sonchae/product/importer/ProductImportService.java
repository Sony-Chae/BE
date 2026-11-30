package com.sonchae.product.importer;

import com.sonchae.category.service.CategoryClassifier;
import com.sonchae.product.domain.Product;
import com.sonchae.product.importer.haccp.HaccpClient;
import com.sonchae.product.importer.haccp.HaccpResponse;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.stock.mapper.StockMapper;
import com.sonchae.stock.mapper.dto.InitialStock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductImportService {

    private static final int PAGE_SIZE = 100;
    private static final int MAX_RETRY = 6;
    private static final Set<String> EMPTY_MARKERS = Set.of("알수없음", "_", "-", "없음");

    private final HaccpClient haccpClient;
    private final ProductMapper productMapper;
    private final StockMapper stockMapper;
    private final CategoryClassifier categoryClassifier;

    /** HACCP API 전체 페이지를 받아 가격을 붙여 product 에 upsert 하고, 재고가 없는 상품은 stock 에 초기 재고를 넣는다. */
    public void importAll() {
        HaccpResponse first = fetchWithRetry(1);
        int totalCount = Integer.parseInt(first.body().totalCount());
        int totalPages = (totalCount + PAGE_SIZE - 1) / PAGE_SIZE;
        log.info("[product-import] 시작: 총 {}건 / {}페이지", totalCount, totalPages);

        int saved = save(first);
        for (int page = 2; page <= totalPages; page++) {
            saved += save(fetchWithRetry(page));
            if (page % 10 == 0) {
                log.info("[product-import] {}/{} 페이지 완료 (누적 {}건)", page, totalPages, saved);
            }
        }
        log.info("[product-import] 완료: 처리 {}건, 현재 product 테이블 {}건", saved, productMapper.count());
    }

    /** 이미 적재된 상품의 category_id 를 raw_category 기준으로 다시 계산한다. (API 호출 없음) */
    public void reclassifyAll() {
        List<String> rawCategories = productMapper.findDistinctRawCategories();
        int updated = 0;
        for (String raw : rawCategories) {
            updated += productMapper.updateCategoryIdByRawCategory(raw, categoryClassifier.classify(raw));
        }
        log.info("[product-import] 카테고리 재분류 완료: 원본 카테고리 {}종, 상품 {}건", rawCategories.size(), updated);
    }

    private int save(HaccpResponse response) {
        List<HaccpResponse.ItemWrapper> items = response.body().items();
        if (items == null || items.isEmpty()) {
            return 0;
        }
        // 같은 페이지 안에서 report_no 가 중복되면 마지막 것만 사용
        Map<String, Product> products = new LinkedHashMap<>();
        items.stream()
                .map(HaccpResponse.ItemWrapper::item)
                .filter(Objects::nonNull)
                .map(this::toProduct)
                .filter(Objects::nonNull)
                .forEach(p -> products.put(p.getReportNo(), p));

        if (products.isEmpty()) {
            return 0;
        }
        productMapper.upsertAll(List.copyOf(products.values()));
        stockMapper.insertInitialIfAbsent(products.keySet().stream()
                .map(reportNo -> InitialStock.of(reportNo, PricePolicy.stock(reportNo)))
                .toList());
        return products.size();
    }

    private Product toProduct(HaccpResponse.Item item) {
        String reportNo = clean(item.prdlstReportNo());
        String name = clean(item.prdlstNm());
        if (reportNo == null || name == null) {
            return null; // 식별자/상품명 없는 데이터는 버린다
        }
        String rawCategory = clean(item.prdkind());
        return Product.builder()
                .reportNo(reportNo)
                .name(name)
                .rawCategory(rawCategory)
                .categoryId(categoryClassifier.classify(rawCategory))
                .productGb(clean(item.productGb()))
                .manufacturer(clean(item.manufacture()))
                .seller(clean(item.seller()))
                .capacity(clean(item.capacity()))
                .allergy(clean(item.allergy()))
                .rawMaterials(clean(item.rawmtrl()))
                .nutrient(clean(item.nutrient()))
                .imageUrl(clean(item.imgurl1()))
                .metaImageUrl(clean(item.imgurl2()))
                .price(PricePolicy.price(reportNo, rawCategory, name))
                .build();
    }

    /** "알수없음", "_", 공백 등은 전부 null 로 통일 */
    private String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.isEmpty() || EMPTY_MARKERS.contains(trimmed) ? null : trimmed;
    }

    private HaccpResponse fetchWithRetry(int page) {
        for (int attempt = 1; ; attempt++) {
            try {
                return haccpClient.fetchPage(page, PAGE_SIZE);
            } catch (RuntimeException e) {
                if (attempt >= MAX_RETRY) {
                    throw e;
                }
                log.warn("[product-import] page {} 실패 ({}회차), 재시도: {}", page, attempt, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().lines().findFirst().orElse(""));
                sleep(Math.min(1000L * attempt, 5000L));
            }
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
