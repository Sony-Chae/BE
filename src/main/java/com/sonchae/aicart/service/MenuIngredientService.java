package com.sonchae.aicart.service;

import com.sonchae.aicart.controller.dto.request.MenuIngredientsRequest;
import com.sonchae.aicart.controller.dto.response.MenuIngredientsResponse;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.LlmReply;
import com.sonchae.aicart.llm.MenuIngredientPrompt;
import com.sonchae.aicart.llm.MenuIngredientPrompt.MenuDraft;
import com.sonchae.aicart.mapper.AiCartMapper;
import com.sonchae.aicart.mapper.dto.CategoryExampleRow;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * ① 메뉴 → 재료. 메뉴마다 처음 한 번 LLM 을 부르고 저장한 뒤 그 결과를 계속 쓴다 (트랜잭션 밖에서 조율).
 * 같은 프롬프트도 실행마다 답이 달라서, 저장해 두면 같은 메뉴에 늘 같은 재료가 나온다.
 */
@Service
public class MenuIngredientService {

    private final AiCartLlmClient llmClient;
    private final AiCartMapper aiCartMapper;
    private final AiCartResultStore store;
    private final String template;

    public MenuIngredientService(AiCartLlmClient llmClient, AiCartMapper aiCartMapper, AiCartResultStore store) {
        this.llmClient = llmClient;
        this.aiCartMapper = aiCartMapper;
        this.store = store;
        this.template = read(MenuIngredientPrompt.TEMPLATE);
    }

    public MenuIngredientsResponse getMenuIngredients(MenuIngredientsRequest request) {
        return MenuIngredientsResponse.from(resolve(request.menu()));
    }

    /** @throws GeneralException LLM 이 재료를 하나도 못 냈을 때 (_NO_INGREDIENTS), LLM 실패 (_LLM_UNAVAILABLE) */
    public List<MenuIngredient> resolve(String menu) {
        String menuName = menu.strip();
        String menuKey = menuKey(menu);
        List<MenuIngredient> stored = store.findMenuIngredients(menuKey, MenuIngredientPrompt.VERSION);
        if (!stored.isEmpty()) {
            return stored;
        }
        List<CategoryExampleRow> categories = aiCartMapper.findCategoryExamples(MenuIngredientPrompt.EXAMPLES_PER_CATEGORY);
        LlmReply reply = llmClient.complete("menu-ingredients", MenuIngredientPrompt.system(template, categories),
                menuName, MenuIngredientPrompt.MAX_TOKENS);
        MenuDraft draft = MenuIngredientPrompt.parse(reply.text(), categories.stream().map(CategoryExampleRow::getId).toList());
        if (draft.ingredients().isEmpty()) {
            throw new GeneralException(AiCartErrorCode._NO_INGREDIENTS); // 저장하지 않는다 — 메뉴 이름이 아닐 수 있다
        }
        store.replaceMenuIngredients(menuKey, menuName, draft, MenuIngredientPrompt.VERSION, llmClient.model());
        return store.findMenuIngredients(menuKey, MenuIngredientPrompt.VERSION);
    }

    /** 저장 열쇠: 공백을 지운 메뉴 이름 (부대 찌개 = 부대찌개) */
    public static String menuKey(String menu) {
        return menu.replaceAll("\\s+", "");
    }

    public MenuIngredient get(Long menuIngredientId) {
        return store.findMenuIngredient(menuIngredientId)
                .orElseThrow(() -> new GeneralException(AiCartErrorCode._MENU_INGREDIENT_NOT_FOUND));
    }

    static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
