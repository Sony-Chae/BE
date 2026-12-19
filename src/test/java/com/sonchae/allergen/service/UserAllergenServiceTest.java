package com.sonchae.allergen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.allergen.controller.dto.request.UserAllergensUpdateRequest;
import com.sonchae.allergen.controller.dto.response.AllergenResponse;
import com.sonchae.allergen.controller.dto.response.AllergensResponse;
import com.sonchae.allergen.controller.dto.response.UserAllergensResponse;
import com.sonchae.global.payload.code.error.AllergenErrorCode;
import com.sonchae.global.payload.code.error.UserErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class UserAllergenServiceTest {

    private static final long MILK = 2L;
    private static final long CRAB = 8L;
    private static final long SHRIMP = 9L;

    @Autowired UserAllergenService userAllergenService;
    @Autowired AllergenService allergenService;
    @Autowired JdbcTemplate jdbc;

    @Test
    void 목록은_23종과_갑각류_묶음을_준다() {
        AllergensResponse response = allergenService.getAllergens();

        assertThat(response.allergens()).hasSize(23);
        assertThat(response.allergens()).extracting(AllergenResponse::id).isSorted();
        assertThat(response.groups()).anySatisfy(g -> {
            assertThat(g.name()).isEqualTo("갑각류");
            assertThat(g.allergenIds()).containsExactly(CRAB, SHRIMP);
        });
    }

    @Test
    void 처음엔_비어_있고_보낸_목록으로_통째로_바뀐다() {
        Long userId = createUser();
        assertThat(userAllergenService.get(userId).allergens()).isEmpty();

        userAllergenService.replace(userId, new UserAllergensUpdateRequest(List.of(SHRIMP, MILK, MILK)));
        UserAllergensResponse replaced = userAllergenService.replace(userId,
                new UserAllergensUpdateRequest(List.of(CRAB, MILK)));

        assertThat(replaced.allergens()).extracting(AllergenResponse::id).containsExactly(MILK, CRAB);
        assertThat(userAllergenService.get(userId).allergens()).extracting(AllergenResponse::name)
                .containsExactly("우유", "게");
    }

    @Test
    void 빈_배열이면_모두_해제된다() {
        Long userId = createUser();
        userAllergenService.replace(userId, new UserAllergensUpdateRequest(List.of(MILK)));

        assertThat(userAllergenService.replace(userId, new UserAllergensUpdateRequest(List.of())).allergens()).isEmpty();
    }

    @Test
    void 없는_알레르기_id_가_섞이면_아무것도_바꾸지_않고_400() {
        Long userId = createUser();
        userAllergenService.replace(userId, new UserAllergensUpdateRequest(List.of(MILK)));

        assertThatThrownBy(() -> userAllergenService.replace(userId, new UserAllergensUpdateRequest(List.of(CRAB, 999L))))
                .isInstanceOf(GeneralException.class)
                .extracting("code").isEqualTo(AllergenErrorCode._UNKNOWN_ALLERGEN);
        assertThat(userAllergenService.get(userId).allergens()).extracting(AllergenResponse::id).containsExactly(MILK);
    }

    @Test
    void 없는_회원이면_404() {
        assertThatThrownBy(() -> userAllergenService.get(-1L))
                .isInstanceOf(GeneralException.class)
                .extracting("code").isEqualTo(UserErrorCode._USER_NOT_FOUND);
    }

    private Long createUser() {
        String providerId = "test-" + UUID.randomUUID();
        jdbc.update("INSERT INTO users (provider, provider_id, nickname) VALUES ('DUMMY', ?, ?)", providerId, providerId);
        return jdbc.queryForObject("SELECT id FROM users WHERE provider_id = ?", Long.class, providerId);
    }
}
