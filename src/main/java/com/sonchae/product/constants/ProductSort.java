package com.sonchae.product.constants;

/** 정렬 옵션. XML 에서 ${} 로 컬럼을 받지 않고 enum 이름으로 분기해서 SQL 인젝션을 막는다. */
public enum ProductSort {
    LATEST,      // 최신 등록순 (id desc)
    PRICE_ASC,   // 낮은 가격순
    PRICE_DESC,  // 높은 가격순
    NAME         // 이름순
}
