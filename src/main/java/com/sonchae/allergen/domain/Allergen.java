package com.sonchae.allergen.domain;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** allergen 1행. labelRequired=false 면 상품 표시에 안 나오므로 원재료로만 거를 수 있다. */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Allergen {
    private Long id;
    private String name;
    private boolean labelRequired;

    public static Allergen of(Long id, String name, boolean labelRequired) {
        return new Allergen(id, name, labelRequired);
    }
}
