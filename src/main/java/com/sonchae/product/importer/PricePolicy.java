package com.sonchae.product.importer;

import java.util.List;
import java.util.Random;

/**
 * 가격/재고 생성 규칙 (API 에 가격이 없어서 더미값을 만든다).
 * - 카테고리(prdkind) 키워드로 가격 범위를 고르고, 그 안에서 값을 뽑는다.
 * - report_no 를 시드로 쓰기 때문에 몇 번을 다시 돌려도 같은 상품은 같은 가격/재고가 나온다.
 */
public final class PricePolicy {

    private record Range(String keyword, int min, int max) {
    }

    // 위에서부터 먼저 매칭되는 키워드를 사용. 필요하면 여기만 고치면 된다.
    private static final List<Range> RANGES = List.of(
            new Range("인삼", 20_000, 80_000),
            new Range("홍삼", 20_000, 80_000),
            new Range("건강기능", 15_000, 60_000),
            new Range("식육", 9_000, 35_000),
            new Range("가공육", 6_000, 18_000),
            new Range("햄", 4_000, 12_000),
            new Range("소시지", 4_000, 12_000),
            new Range("베이컨", 5_000, 13_000),
            new Range("수산", 7_000, 30_000),
            new Range("젓갈", 6_000, 25_000),
            new Range("견과", 5_000, 25_000),
            new Range("땅콩", 5_000, 25_000),
            new Range("튀김", 6_000, 16_000),
            new Range("만두", 5_000, 13_000),
            new Range("떡", 3_000, 9_000),
            new Range("면", 1_000, 6_000),
            new Range("김치", 7_000, 30_000),
            new Range("절임", 3_000, 10_000),
            new Range("장", 4_000, 18_000),       // 된장, 고추장, 청국장, 간장 등
            new Range("고춧가루", 10_000, 35_000),
            new Range("조미", 2_000, 9_000),
            new Range("소스", 2_500, 8_000),
            new Range("우유", 1_500, 5_000),
            new Range("유가공", 1_500, 7_000),
            new Range("치즈", 3_000, 12_000),
            new Range("발효유", 1_000, 5_000),
            new Range("아이스크림", 1_000, 6_000),
            new Range("빙과", 800, 3_000),
            new Range("음료", 1_000, 4_000),
            new Range("커피", 2_000, 12_000),
            new Range("차", 3_000, 15_000),
            new Range("과자", 1_200, 5_000),
            new Range("캔디", 1_000, 4_000),
            new Range("초콜릿", 1_500, 8_000),
            new Range("빵", 1_500, 6_000),
            new Range("도시락", 3_500, 7_000),
            new Range("즉석", 2_500, 8_000)
    );
    private static final Range DEFAULT = new Range("", 2_000, 15_000);

    private static final double SET_MULTIPLIER = 3.0; // "세트" 상품은 3배

    private PricePolicy() {
    }

    public static int price(String reportNo, String category, String name) {
        Range range = findRange(category);
        int value = range.min() + random(reportNo, 1).nextInt(range.max() - range.min() + 1);
        if (name != null && name.contains("세트")) {
            value = (int) (value * SET_MULTIPLIER);
        }
        return Math.max(100, Math.round(value / 100f) * 100); // 100원 단위
    }

    /** 상품마다 최소 재고. 적재 직후 바로 주문할 수 있도록 품절 상품은 만들지 않는다. */
    public static final int MIN_STOCK = 5;
    private static final int MAX_STOCK = 300;

    /** MIN_STOCK ~ MAX_STOCK 개. */
    public static int stock(String reportNo) {
        return MIN_STOCK + random(reportNo, 2).nextInt(MAX_STOCK - MIN_STOCK + 1);
    }

    private static Range findRange(String category) {
        if (category == null) {
            return DEFAULT;
        }
        return RANGES.stream()
                .filter(r -> category.contains(r.keyword()))
                .findFirst()
                .orElse(DEFAULT);
    }

    private static Random random(String reportNo, int salt) {
        return new Random(reportNo.hashCode() * 31L + salt);
    }
}
