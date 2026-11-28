package com.sonchae.global.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI sonChaeOpenApi() {
        return new OpenAPI().info(new Info()
                .title("SonChae API")
                .description("재고관리 커머스 서비스 API")
                .version("v1"));
    }
}
