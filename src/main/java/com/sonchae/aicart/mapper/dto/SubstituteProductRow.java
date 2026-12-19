package com.sonchae.aicart.mapper.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 대신할 상품 판정에 보낼 상품 (이름에 메뉴 이름이 든 상품) */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class SubstituteProductRow {
    private Long id;
    private String name;
    private String rawMaterials;

    /** 테스트·측정용. 운영 코드는 매퍼가 채운다 */
    public static SubstituteProductRow of(Long id, String name, String rawMaterials) {
        return new SubstituteProductRow(id, name, rawMaterials);
    }
}
