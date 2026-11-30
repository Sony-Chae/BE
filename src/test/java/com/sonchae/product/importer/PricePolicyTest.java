package com.sonchae.product.importer;

import static org.assertj.core.api.Assertions.assertThat;

import com.sonchae.product.importer.haccp.HaccpResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PricePolicyTest {

    @Test
    void 같은_상품은_항상_같은_가격과_재고() {
        assertThat(PricePolicy.price("201604432953", "튀김식품", "깐쇼새우"))
                .isEqualTo(PricePolicy.price("201604432953", "튀김식품", "깐쇼새우"));
        assertThat(PricePolicy.stock("201604432953")).isEqualTo(PricePolicy.stock("201604432953"));
    }

    @Test
    void 카테고리_범위_안에서_100원_단위() {
        for (int i = 0; i < 1000; i++) {
            int price = PricePolicy.price("R" + i, "과자", "아무과자");
            assertThat(price).isBetween(1_200, 5_000);
            assertThat(price % 100).isZero();
        }
    }

    @Test
    void 재고는_최소_5개_이상() {
        for (int i = 0; i < 1000; i++) {
            assertThat(PricePolicy.stock("R" + i)).isBetween(PricePolicy.MIN_STOCK, 300);
        }
    }

    @Test
    void 세트상품은_더_비싸다() {
        assertThat(PricePolicy.price("X1", "과자", "쿠키 세트"))
                .isGreaterThan(PricePolicy.price("X1", "과자", "쿠키"));
    }

    @Test
    void 실제_응답_형태_파싱() {
        String json = """
                {"body":{"items":[{"item":{"prdlstNm":"깐쇼새우","prdkind":"튀김식품",
                "prdlstReportNo":"201604432953","barcode":"알수없음","unknownField":"x"}}],
                "totalCount":"14602","pageNo":"3","numOfRows":"100"},
                "header":{"resultCode":"OK","resultMessage":"success"}}
                """;
        HaccpResponse res = JsonMapper.builder().build().readValue(json, HaccpResponse.class);
        assertThat(res.body().totalCount()).isEqualTo("14602");
        assertThat(res.body().items().get(0).item().prdlstNm()).isEqualTo("깐쇼새우");
    }
}
