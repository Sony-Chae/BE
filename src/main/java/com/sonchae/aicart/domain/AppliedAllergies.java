package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.AllergySource;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;

/** 이번 요청에 적용할 알레르기: 어디서 왔는지(저장값 / 이번 요청), 해석 결과, 상품 거르기 */
public record AppliedAllergies(AllergySource source, Resolution resolution, AllergyFilter filter) {

    public static AppliedAllergies of(AllergySource source, Resolution resolution, AllergyFilter filter) {
        return new AppliedAllergies(source, resolution, filter);
    }
}
