package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import com.sonchae.allergen.domain.AllergenMatcher;
import com.sonchae.allergen.domain.ProductAllergen;
import java.util.Set;

/**
 * 사용자 알레르기 기준으로 상품을 판정한다 ({@link AllergyVerdict}).
 *
 * <ol>
 *   <li>거를 알레르기가 없으면 전부 ABSENT</li>
 *   <li>표시·원재료 키워드에 하나라도 걸리면 PRESENT</li>
 *   <li>안 걸렸고 표시(allergy)가 있으면 ABSENT — 제조사 표시를 믿는다</li>
 *   <li>표시가 없으면 UNCONFIRMED — 원재료로 "들어 있다" 는 알 수 있어도 "없다" 는 장담 못 한다.
 *       원재료가 한 가지("건고추 100%")여도 같다. 표시를 가리고 원재료만으로 판정해 보니 한 가지 상품 약 145개 중
 *       15개가 표시에는 알레르기가 있었다 (키워드에 없는 이름, "쌀 99%", 원재료가 표시보다 적게 적힘.
 *       docs/ai-cart-measurements.md 6-3)</li>
 * </ol>
 * 검색할 때마다 그 자리에서 판정한다. product_allergen(배치 결과)을 보지 않는 이유: 배치 뒤에 들어온 상품이나
 * 키워드를 바꾼 뒤 재계산 전에는 행이 없어 안전한 상품처럼 보인다.
 */
public final class AllergyFilter {

    private final Set<Long> allergenIds;
    private final AllergenMatcher matcher;

    private AllergyFilter(Set<Long> allergenIds, AllergenMatcher matcher) {
        this.allergenIds = allergenIds;
        this.matcher = matcher;
    }

    public static AllergyFilter of(Resolution resolution, AllergenMatcher matcher) {
        return new AllergyFilter(resolution.allergenIds(), matcher);
    }

    /** 측정용: 알레르기 id 를 직접 준다 */
    public static AllergyFilter of(Set<Long> allergenIds, AllergenMatcher matcher) {
        return new AllergyFilter(Set.copyOf(allergenIds), matcher);
    }

    public boolean isActive() {
        return !allergenIds.isEmpty();
    }

    public AllergyVerdict judge(Long productId, String allergyLabel, String rawMaterials) {
        if (!isActive()) {
            return AllergyVerdict.ABSENT;
        }
        boolean present = matcher.match(productId, allergyLabel, rawMaterials).stream()
                .map(ProductAllergen::getAllergenId)
                .anyMatch(allergenIds::contains);
        if (present) {
            return AllergyVerdict.PRESENT;
        }
        if (hasLabel(allergyLabel)) {
            return AllergyVerdict.ABSENT;
        }
        return AllergyVerdict.UNCONFIRMED;
    }

    /** "알 수 없음" 은 표시가 없는 것과 같다. "해당없음" 은 제조사가 없다고 적은 것이라 표시로 본다 */
    public static boolean hasLabel(String allergyLabel) {
        if (allergyLabel == null) {
            return false;
        }
        String normalized = allergyLabel.replaceAll("\\s+", "");
        return !normalized.isEmpty() && !normalized.contains("알수없") && !normalized.contains("일수없");
    }
}
