package com.sonchae.aicart.mapper.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** 소분류 하나와 상품 이름 예시 (① 프롬프트용) */
@Getter
@NoArgsConstructor
public class CategoryExampleRow {
    private Long id;
    private String name;
    private String examples; // "콘칩, 맛짱, 오잉, 플랑"
}
