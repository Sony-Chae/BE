package com.sonchae.product.importer;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 평소에는 동작하지 않고, 아래처럼 플래그를 줘서 실행할 때만 적재한다.
 * ./gradlew bootRun --args='--haccp.import.enabled=true'
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "haccp.import.enabled", havingValue = "true")
public class ProductImportRunner implements ApplicationRunner {

    private final ProductImportService productImportService;

    @Override
    public void run(ApplicationArguments args) {
        productImportService.importAll();
    }
}
