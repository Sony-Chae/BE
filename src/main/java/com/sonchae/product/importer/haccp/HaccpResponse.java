package com.sonchae.product.importer.haccp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * HACCP 제품정보 API 응답. 명세와 달리 실제 응답은 items 가 [{ "item": {...} }] 배열이고 값은 전부 문자열이다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record HaccpResponse(Header header, Body body) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Header(String resultCode, String resultMessage) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Body(List<ItemWrapper> items, String totalCount, String pageNo, String numOfRows) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemWrapper(Item item) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(
            String prdlstReportNo,
            String productGb,
            String prdlstNm,
            String rawmtrl,
            String allergy,
            String nutrient,
            String barcode,
            String prdkind,
            String prdkindstate,
            String manufacture,
            String seller,
            String capacity,
            String imgurl1,
            String imgurl2
    ) {
    }
}
