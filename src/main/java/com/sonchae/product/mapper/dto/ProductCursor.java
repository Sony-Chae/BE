package com.sonchae.product.mapper.dto;

import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.product.constants.ProductSort;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 무한스크롤 커서. 직전 페이지 마지막 상품의 (정렬 키, id) 를 담는다.
 * 클라이언트에는 "SORT:id:정렬값" 을 Base64URL 로 감싼 불투명 문자열로 내보낸다.
 * 정렬을 바꿨는데 이전 커서를 보내면 다른 정렬 키로 해석되므로 sort 까지 넣어 검증한다.
 *
 * @param price 실제 판매가(할인가 우선). LATEST·NAME 에서는 null
 * @param name  NAME 정렬에서만 사용
 */
public record ProductCursor(ProductSort sort, Long id, Integer price, String name) {

    private static final String DELIMITER = ":";

    public static ProductCursor from(ProductSummaryRow last, ProductSort sort) {
        return switch (sort) {
            case LATEST -> new ProductCursor(sort, last.getId(), null, null);
            case PRICE_ASC, PRICE_DESC -> new ProductCursor(sort, last.getId(), last.getSalePrice(), null);
            case NAME -> new ProductCursor(sort, last.getId(), null, last.getName());
        };
    }

    /** 요청의 cursor 문자열을 해석한다. 형식이 틀리거나 요청 sort 와 다르면 400. */
    public static ProductCursor decode(String encoded, ProductSort sort) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            // 상품명에 ':' 가 있을 수 있어 앞의 두 구분자에서만 자른다
            String[] parts = raw.split(DELIMITER, 3);
            if (parts.length != 3 || !ProductSort.valueOf(parts[0]).equals(sort)) {
                throw new GeneralException(ProductErrorCode._INVALID_CURSOR);
            }
            Long id = Long.parseLong(parts[1]);
            return switch (sort) {
                case LATEST -> new ProductCursor(sort, id, null, null);
                case PRICE_ASC, PRICE_DESC -> new ProductCursor(sort, id, Integer.parseInt(parts[2]), null);
                case NAME -> new ProductCursor(sort, id, null, parts[2]);
            };
        } catch (IllegalArgumentException e) { // Base64 오류, 숫자 형식 오류, 없는 enum 이름
            throw new GeneralException(ProductErrorCode._INVALID_CURSOR);
        }
    }

    public String encode() {
        String value = switch (sort) {
            case LATEST -> "";
            case PRICE_ASC, PRICE_DESC -> String.valueOf(price);
            case NAME -> name;
        };
        String raw = sort.name() + DELIMITER + id + DELIMITER + value;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
