package com.sonchae.category.domain;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class Category {
    private Long id;
    private String name;
    private Long parentId;   // 대분류면 null
    private Integer depth;   // 1=대분류, 2=소분류
    private Integer sortOrder;
}
