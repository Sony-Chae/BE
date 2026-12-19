package com.sonchae.allergen.domain;

import com.sonchae.allergen.constants.AllergenKeywordScope;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** allergen_keyword 1행. 키워드는 공백 없이 저장돼 있다. */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class AllergenKeyword {
    private Long allergenId;
    private String keyword;
    private AllergenKeywordScope scope;

    public static AllergenKeyword of(Long allergenId, String keyword, AllergenKeywordScope scope) {
        return new AllergenKeyword(allergenId, keyword, scope);
    }
}
