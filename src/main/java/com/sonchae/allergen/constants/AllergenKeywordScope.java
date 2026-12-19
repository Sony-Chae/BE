package com.sonchae.allergen.constants;

/**
 * 키워드를 어디에 대 보는가 (allergen_keyword.scope).
 *
 * <ul>
 *   <li>USER  — 사용자가 말한 이름을 알레르기로 바꿀 때. 완전히 같은 단어만 인정한다 ("밀크" 가 밀로 잡히면 안 되므로)</li>
 *   <li>LABEL — product.allergy (표시) 에 포함되는지</li>
 *   <li>RAW   — product.raw_materials (원재료) 에 포함되는지</li>
 * </ul>
 */
public enum AllergenKeywordScope {
    USER,
    LABEL,
    RAW
}
