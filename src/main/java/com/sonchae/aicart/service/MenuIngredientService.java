package com.sonchae.aicart.service;

import com.sonchae.aicart.controller.dto.request.MenuIngredientsRequest;
import com.sonchae.aicart.controller.dto.response.MenuIngredientsResponse;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.LlmReply;
import com.sonchae.aicart.llm.ExtraIngredientPrompt;
import com.sonchae.aicart.llm.MenuIngredientDraft;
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
    private final String extraTemplate;

    public MenuIngredientService(AiCartLlmClient llmClient, AiCartMapper aiCartMapper, AiCartResultStore store) {
        this.llmClient = llmClient;
        this.aiCartMapper = aiCartMapper;
        this.store = store;
        this.template = read(MenuIngredientPrompt.TEMPLATE);
        this.extraTemplate = read(ExtraIngredientPrompt.TEMPLATE);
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

    /**
     * 요리의 재료 목록에 없는 재료를 사용자가 더 넣어 달라고 했을 때, 그 재료 하나의 단서를 만든다 (LLM 1번, 싼 모델).
     * 요리의 재료 목록은 건드리지 않고 "요리+재료" 열쇠로 따로 저장해 같은 요청에 다시 쓴다.
     * 재료 이름은 사용자가 말한 그대로, 취향 재료로 둔다. LLM 이 단서를 못 내면 우리 마트에 없는 재료로 저장한다.
     *
     * @throws GeneralException LLM 실패 (_LLM_UNAVAILABLE)
     */
    public MenuIngredient resolveExtra(String menu, String ingredient) {
        String menuName = menu.strip();
        String name = ingredient.strip();
        String key = extraKey(menu, ingredient);
        List<MenuIngredient> stored = store.findMenuIngredients(key, ExtraIngredientPrompt.VERSION);
        if (!stored.isEmpty()) {
            return stored.getFirst();
        }
        List<CategoryExampleRow> categories = aiCartMapper.findCategoryExamples(MenuIngredientPrompt.EXAMPLES_PER_CATEGORY);
        LlmReply reply = llmClient.complete("extra-ingredient", MenuIngredientPrompt.system(extraTemplate, categories),
                ExtraIngredientPrompt.user(menuName, name), ExtraIngredientPrompt.MAX_TOKENS, ExtraIngredientPrompt.MODEL);
        List<MenuIngredientDraft> drafts = MenuIngredientPrompt.parse(reply.text(),
                categories.stream().map(CategoryExampleRow::getId).toList()).ingredients();
        MenuIngredientDraft draft = drafts.isEmpty()
                ? new MenuIngredientDraft(name, List.of(), List.of(), List.of(), List.of(), null, true, false)
                : new MenuIngredientDraft(name, drafts.getFirst().categoryIds(), drafts.getFirst().nameKeywords(),
                        drafts.getFirst().features(), drafts.getFirst().excludes(), drafts.getFirst().criteria(), true, false);
        store.insertExtraIngredient(key, menuName, draft, ExtraIngredientPrompt.VERSION, ExtraIngredientPrompt.MODEL);
        return store.findMenuIngredients(key, ExtraIngredientPrompt.VERSION).getFirst();
    }

    /** 추가 재료의 저장 열쇠: "요리+재료" (요리의 재료 목록 열쇠와 겹치지 않는다). 열 길이 100자에 맞춘다 */
    static String extraKey(String menu, String ingredient) {
        String key = menuKey(menu) + "+" + menuKey(ingredient);
        return key.length() <= 100 ? key : key.substring(0, 100);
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
