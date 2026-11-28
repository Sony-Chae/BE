package com.sonchae.coupon.domain;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class Coupon {
    private Long id;
    private String name;
    private Integer totalQuantity;
    private Integer issuedQuantity;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isSoldOut() {
        return issuedQuantity >= totalQuantity;
    }
}
