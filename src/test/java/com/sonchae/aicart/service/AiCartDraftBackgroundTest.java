package com.sonchae.aicart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.List;
import java.util.Set;
import com.sonchae.aicart.scheduler.AiCartDraftRecoveryScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 처음 보는 메뉴: 기다리지 않고 (ready-wait 0) 준비 중 초안을 돌려주고, 백그라운드가 끝나면 알림을 남긴다. 멈춘 준비 정리도 */
@SpringBootTest(properties = "ai-cart.draft.ready-wait=0ms")
@DisplayName("AI 장바구니 초안: 백그라운드 준비")
class AiCartDraftBackgroundTest {

    private static final String MENU = "테스트백그라운드메뉴";
    private static final String PROVIDER_ID = "test-ai-cart-draft-bg";

    @Autowired AiCartDraftService draftService;
    @Autowired JdbcTemplate jdbc;
    @Autowired AiCartDraftStore draftStore;
    @Autowired AiCartDraftRecoveryScheduler recoveryScheduler;
    @MockitoBean AiCartLlmClient llmClient;

    private Long userId;

    @BeforeEach
    void setUp() {
        cleanUp();
        jdbc.update("INSERT INTO users (provider, provider_id, nickname) VALUES ('DUMMY', ?, '테스트')", PROVIDER_ID);
        userId = jdbc.queryForObject("SELECT id FROM users WHERE provider = 'DUMMY' AND provider_id = ?", Long.class, PROVIDER_ID);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE n FROM notification n JOIN users u ON u.id = n.user_id WHERE u.provider_id = ?", PROVIDER_ID);
        jdbc.update("DELETE d FROM ai_cart_draft d JOIN users u ON u.id = d.user_id WHERE u.provider_id = ?", PROVIDER_ID);
        jdbc.update("DELETE FROM users WHERE provider_id = ?", PROVIDER_ID);
        jdbc.update("DELETE FROM ai_menu WHERE menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_menu_ingredient WHERE menu_key = ?", MENU);
    }

    @Test
    @DisplayName("재료 뽑기가 실패하면 초안은 준비 실패가 되고 실패 알림이 간다")
    void 준비_실패는_알림으로() throws InterruptedException {
        when(llmClient.complete(anyString(), anyString(), anyString(), anyInt()))
                .thenThrow(new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE));

        Long draftId = draftService.create(userId, List.of(MENU));

        String type = null;
        for (int i = 0; i < 50 && type == null; i++) {
            Thread.sleep(100);
            type = jdbc.query("SELECT type FROM notification WHERE user_id = ? AND target_id = ?",
                    rs -> rs.next() ? rs.getString(1) : null, userId, draftId);
        }
        assertThat(type).isEqualTo("AI_CART_DRAFT_FAILED");
        assertThat(draftService.get(userId, draftId).status()).isEqualTo(DraftStatus.FAILED);
    }

    @Test
    @DisplayName("멈춘 준비 정리: 5분 넘게 준비 중인 초안만 실패로 바꾸고 실패 알림을 한 번 보낸다")
    void 멈춘_준비는_실패로() {
        Long stale = draftStore.create(userId, Set.of(), List.of(AiCartDraftStore.MenuSeed.of(MENU, MENU)));
        Long fresh = draftStore.create(userId, Set.of(), List.of(AiCartDraftStore.MenuSeed.of(MENU, MENU)));
        jdbc.update("UPDATE ai_cart_draft SET updated_at = NOW(6) - INTERVAL 10 MINUTE WHERE id = ?", stale);

        recoveryScheduler.failStalePreparing();
        recoveryScheduler.failStalePreparing(); // 두 번 돌아도 한 번만 바뀌고 한 번만 알린다

        assertThat(draftService.get(userId, stale).status()).isEqualTo(DraftStatus.FAILED);
        assertThat(draftService.get(userId, fresh).status()).isEqualTo(DraftStatus.PREPARING);
        assertThat(jdbc.queryForList("SELECT type FROM notification WHERE user_id = ? AND target_id = ?", String.class, userId, stale))
                .containsExactly("AI_CART_DRAFT_FAILED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND target_id = ?", Integer.class,
                userId, fresh)).isZero();
        assertThat(draftStore.markFailed(stale)).isFalse(); // 늦게 끝난 준비는 상태를 못 바꾸니 알리지 않는다
    }
}
