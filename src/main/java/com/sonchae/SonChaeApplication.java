package com.sonchae;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/**
 * UserDetailsServiceAutoConfiguration 제외: 아이디/비밀번호 로그인을 쓰지 않고 JWT 필터로만 인증하므로,
 * 기본 인메모리 사용자("Using generated security password ...")가 만들어지지 않게 한다.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class SonChaeApplication {

    public static void main(String[] args) {
        SpringApplication.run(SonChaeApplication.class, args);
    }
}
