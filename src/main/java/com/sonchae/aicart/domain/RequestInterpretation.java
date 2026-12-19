package com.sonchae.aicart.domain;

import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import java.util.List;

/**
 * 사용자 말 한 번을 해석한 결과.
 *
 * @param menus       만들 요리 (없으면 빈 목록)
 * @param allergens   거를 알레르기 (23종)
 * @param unsupported 23종에 없어 걸러낼 수 없는 이름. 사용자에게 그대로 알린다
 */
public record RequestInterpretation(List<String> menus, List<Allergen> allergens, List<String> unsupported) {

    public static RequestInterpretation of(List<String> menus, Resolution allergies) {
        return new RequestInterpretation(List.copyOf(menus), allergies.allergens(), allergies.unsupported());
    }
}
