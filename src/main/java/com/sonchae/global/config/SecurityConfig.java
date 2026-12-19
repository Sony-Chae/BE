package com.sonchae.global.config;

import com.sonchae.global.security.handler.JwtAccessDeniedHandler;
import com.sonchae.global.security.handler.JwtAuthenticationEntryPoint;
import com.sonchae.global.security.jwt.JwtAuthenticationFilter;
import com.sonchae.global.security.jwt.JwtProvider;
import jakarta.servlet.DispatcherType;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
            "/error",
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
            // 부하 테스트 중 Prometheus/Grafana 가 수집 (외부 노출 시 막을 것)
            "/actuator/health", "/actuator/prometheus", "/actuator/metrics/**",
            "/ping",
            "/api/auth/kakao", "/api/auth/reissue", "/api/auth/logout",
            // DevTokenController 는 loadtest 프로필에서만 빈이 생성되므로 다른 프로필에선 404
            "/dev/**",
            // 외부 PG 가 부르는 콜백. 우리 토큰을 가질 수 없어 인증을 걸 수 없다.
            // 본문을 믿지 않고 PG 에 직접 조회해 확인하므로 위조 요청은 아무것도 바꾸지 못한다
            // (ChargeService.applyFromWebhook). 서명 검증은 보안 키를 받은 뒤 추가한다
            "/api/webhooks/**"
    };

    private static final String[] PUBLIC_GET_PATHS = {
            "/api/products/**", "/api/categories/**", "/api/popular-searches", "/api/coupons/**", "/api/allergens"
    };

    private final JwtProvider jwtProvider;
    private final JwtAuthenticationEntryPoint authenticationEntryPoint;
    private final JwtAccessDeniedHandler accessDeniedHandler;

    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // SSE 가 끝날 때 서블릿이 같은 요청을 한 번 더 태운다. 처음 요청에서 이미 인증했고 토큰 필터는 다시 돌지 않는다
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                // @Bean 으로 등록하면 서블릿 필터로도 자동 등록돼 두 번 걸리므로 여기서만 생성한다
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        // 로그인한 요청은 브라우저가 확인 요청(preflight)을 먼저 보낸다. 결과를 기억하게 해 왕복을 줄인다
        config.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
