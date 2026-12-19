package com.sonchae.aicart.mapper.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** 상품 id 와 이름 (초안 보여주기) */
@Getter
@NoArgsConstructor
public class ProductNameRow {
    private Long id;
    private String name;
}
