package com.sonchae.allergen.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 키워드 시드 마이그레이션을 추가하거나 상품을 다시 적재한 뒤 product_allergen 을 다시 계산할 때 사용.
 * ./gradlew bootRun --args='--allergen.recalculate.enabled=true --spring.main.web-application-type=none'
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "allergen.recalculate.enabled", havingValue = "true")
public class AllergenRecalculateRunner implements ApplicationRunner {

    private final AllergenRecalculateService allergenRecalculateService;

    @Override
    public void run(ApplicationArguments args) {
        allergenRecalculateService.recalculateAll();
    }
}
