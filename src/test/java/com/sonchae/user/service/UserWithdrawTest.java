package com.sonchae.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sonchae.global.payload.code.error.UserErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.global.security.jwt.JwtProvider;
import com.sonchae.search.service.RecentSearchService;
import com.sonchae.user.constants.Provider;
import com.sonchae.user.constants.Role;
import com.sonchae.user.domain.User;
import com.sonchae.user.mapper.UserMapper;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 새 회원을 만들어 검사하고 끝나면 롤백한다 (로컬 DB 데이터는 건드리지 않는다). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("회원 탈퇴")
class UserWithdrawTest {

    @Autowired UserService userService;
    @Autowired UserMapper userMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtProvider jwtProvider;
    @Autowired MockMvc mockMvc;
    @MockitoBean RecentSearchService recentSearchService;   // Redis 는 롤백되지 않아 호출만 확인한다

    private String providerId;
    private Long userId;

    @BeforeEach
    void setUp() {
        providerId = "test-" + UUID.randomUUID();
        User user = User.createKakaoUser(providerId, "채소", "a@example.com", "https://example.com/a.png");
        userMapper.insert(user);
        userId = user.getId();
    }

    @Test
    void 개인정보와_개인_데이터는_지우고_주문은_남긴다() {
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, 1, 1)", userId);
        jdbc.update("INSERT INTO ai_cart_draft (user_id, status, request_message) VALUES (?, 'COMMITTED', '된장찌개')", userId);
        Long draftId = jdbc.queryForObject("SELECT id FROM ai_cart_draft WHERE user_id = ?", Long.class, userId);
        jdbc.update("INSERT INTO user_diet (user_id, low_calorie) VALUES (?, TRUE)", userId);
        jdbc.update("INSERT INTO notification_setting (user_id, enabled) VALUES (?, FALSE)", userId);
        jdbc.update("INSERT INTO restock_subscription (user_id, product_id) VALUES (?, 1)", userId);
        jdbc.update("INSERT INTO orders (user_id, ai_cart_draft_id, items_amount, total_amount, expires_at) "
                + "VALUES (?, ?, 1000, 1000, NOW(6))", userId, draftId);

        userService.withdraw(userId);

        assertThat(userMapper.findById(userId)).isEmpty();
        var row = jdbc.queryForMap("SELECT * FROM users WHERE id = ?", userId);
        assertThat(row.get("provider_id")).isEqualTo("withdrawn-" + userId);
        assertThat(row.get("nickname")).isEqualTo("탈퇴한 회원");
        assertThat(row.get("email")).isNull();
        assertThat(row.get("profile_image_url")).isNull();
        assertThat(row.get("withdrawn_at")).isNotNull();
        for (String table : new String[]{"cart_item", "ai_cart_draft", "user_diet", "notification_setting", "restock_subscription"}) {
            assertThat(count(table)).as(table).isZero();
        }
        assertThat(count("orders")).isEqualTo(1);
        verify(recentSearchService).deleteAll(userId);
    }

    @Test
    void 같은_카카오_계정으로_새로_가입할_수_있다() {
        userService.withdraw(userId);
        assertThat(userMapper.findByProviderAndProviderId(Provider.KAKAO, providerId)).isEmpty();

        User again = User.createKakaoUser(providerId, "채소", null, null);
        userMapper.insert(again);

        assertThat(again.getId()).isNotEqualTo(userId);
    }

    @Test
    void 두_번_탈퇴하면_NOT_FOUND() {
        userService.withdraw(userId);

        assertThatThrownBy(() -> userService.withdraw(userId))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(UserErrorCode._USER_NOT_FOUND);
    }

    @Test
    void API_는_204_와_함께_리프레시_쿠키를_지우고_토큰이_없으면_401() throws Exception {
        mockMvc.perform(delete("/api/users/me")).andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/users/me")
                        .header("Authorization", "Bearer " + jwtProvider.createAccessToken(userId, Role.USER)))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refreshToken", 0))
                .andExpect(cookie().path("refreshToken", "/api/auth"));

        assertThat(userMapper.findById(userId)).isEmpty();
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE user_id = ?", Integer.class, userId);
    }
}
