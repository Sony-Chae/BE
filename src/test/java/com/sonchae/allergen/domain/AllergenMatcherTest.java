package com.sonchae.allergen.domain;

import static com.sonchae.allergen.constants.AllergenKeywordScope.LABEL;
import static com.sonchae.allergen.constants.AllergenKeywordScope.RAW;
import static com.sonchae.allergen.constants.AllergenKeywordScope.USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.sonchae.allergen.constants.AllergenSource;
import java.util.List;
import org.junit.jupiter.api.Test;

class AllergenMatcherTest {

    private static final long MILK = 2L;
    private static final long SOY = 5L;
    private static final long WHEAT = 6L;
    private static final long SHRIMP = 9L;

    /** 시드(V202612152033)의 일부를 그대로 옮겨 실제 키워드 모양으로 검증한다. */
    private final AllergenMatcher matcher = AllergenMatcher.from(List.of(
            AllergenKeyword.of(MILK, "우유", LABEL),
            AllergenKeyword.of(MILK, "우유", RAW),
            AllergenKeyword.of(MILK, "분유", RAW),
            AllergenKeyword.of(MILK, "유청", RAW),
            AllergenKeyword.of(MILK, "버터", RAW),
            AllergenKeyword.of(SOY, "콩", USER),
            AllergenKeyword.of(SOY, "대두", LABEL),
            AllergenKeyword.of(SOY, "대두", RAW),
            AllergenKeyword.of(WHEAT, "밀", LABEL),
            AllergenKeyword.of(WHEAT, "밀", RAW),
            AllergenKeyword.of(WHEAT, "소맥", RAW),
            AllergenKeyword.of(SHRIMP, "새우", LABEL),
            AllergenKeyword.of(SHRIMP, "새우", RAW)
    ));

    @Test
    void 표시에_적힌_알레르기는_LABEL_로_판정한다() {
        List<ProductAllergen> result = matcher.match(1L, "대두함유,밀", null);

        assertThat(result).extracting(ProductAllergen::getAllergenId, ProductAllergen::getSource)
                .containsExactlyInAnyOrder(tuple(SOY, AllergenSource.LABEL), tuple(WHEAT, AllergenSource.LABEL));
    }

    @Test
    void 표시에_없어도_원재료에_있으면_RAW_로_판정한다() {
        // 덤프 1번 상품: allergy 는 NULL 인데 원재료에 새우가 있다
        List<ProductAllergen> result = matcher.match(1L, null, "찹쌀,김,참깨,새우,멸치");

        assertThat(result).extracting(ProductAllergen::getAllergenId, ProductAllergen::getSource, ProductAllergen::getMatchedKeyword)
                .containsExactly(tuple(SHRIMP, AllergenSource.RAW, "새우"));
    }

    @Test
    void 원재료의_가공_원료_이름으로도_잡는다() {
        List<ProductAllergen> result = matcher.match(1L, null, "설탕,탈지분유,소맥분");

        assertThat(result).extracting(ProductAllergen::getAllergenId, ProductAllergen::getMatchedKeyword)
                .containsExactlyInAnyOrder(tuple(MILK, "분유"), tuple(WHEAT, "소맥"));
    }

    @Test
    void 공백이_끼어_있어도_잡는다() {
        assertThat(matcher.match(1L, null, "유 청 분말")).extracting(ProductAllergen::getAllergenId)
                .containsExactly(MILK);
    }

    @Test
    void 표시와_원재료_양쪽에서_걸리면_근거별로_2행이다() {
        List<ProductAllergen> result = matcher.match(1L, "우유", "우유,설탕");

        assertThat(result).extracting(ProductAllergen::getAllergenId, ProductAllergen::getSource)
                .containsExactlyInAnyOrder(tuple(MILK, AllergenSource.LABEL), tuple(MILK, AllergenSource.RAW));
    }

    @Test
    void 같은_알레르기는_컬럼마다_1행만_남기고_가장_긴_키워드를_근거로_적는다() {
        AllergenMatcher withLongKeyword = AllergenMatcher.from(List.of(
                AllergenKeyword.of(MILK, "분유", RAW),
                AllergenKeyword.of(MILK, "탈지분유", RAW),
                AllergenKeyword.of(MILK, "버터", RAW)
        ));

        List<ProductAllergen> result = withLongKeyword.match(1L, null, "탈지분유,버터");

        assertThat(result).extracting(ProductAllergen::getMatchedKeyword).containsExactly("탈지분유");
    }

    @Test
    void 해당없음_표시는_아무것도_걸리지_않는다() {
        assertThat(matcher.match(1L, "해당없음", "찹쌀,김")).isEmpty();
        assertThat(matcher.match(1L, "알러지유발식품없음", null)).isEmpty();
    }

    @Test
    void 빈_값은_아무것도_걸리지_않는다() {
        assertThat(matcher.match(1L, null, null)).isEmpty();
        assertThat(matcher.match(1L, "  ", "")).isEmpty();
    }

    @Test
    void USER_키워드는_상품_판정에_쓰지_않는다() {
        // USER 의 '콩' 이 원재료에 쓰이면 완두콩·땅콩까지 대두로 걸린다. 원재료는 RAW 키워드('대두')만 본다
        assertThat(matcher.match(1L, null, "완두콩,땅콩")).isEmpty();
    }

    @Test
    void 판정_결과에_상품_id_를_담는다() {
        assertThat(matcher.match(42L, "새우", null)).extracting(ProductAllergen::getProductId).containsExactly(42L);
    }
}
