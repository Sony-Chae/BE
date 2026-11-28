package com.sonchae.product.importer;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 분류 규칙(CategoryClassifier)을 바꾼 뒤 기존 상품에 다시 적용할 때 사용.
 * ./gradlew bootRun --args='--product.reclassify.enabled=true --spring.main.web-application-type=none'
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "product.reclassify.enabled", havingValue = "true")
public class ProductReclassifyRunner implements ApplicationRunner {

    private final ProductImportService productImportService;

    @Override
    public void run(ApplicationArguments args) {
        productImportService.reclassifyAll();
    }
}
