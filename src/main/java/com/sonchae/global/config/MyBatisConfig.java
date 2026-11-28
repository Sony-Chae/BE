package com.sonchae.global.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan(basePackages = "com.sonchae", annotationClass = org.apache.ibatis.annotations.Mapper.class)
public class MyBatisConfig {
}
