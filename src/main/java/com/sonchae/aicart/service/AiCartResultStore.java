package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.domain.MenuFitJudgement;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.domain.Substitute;
import com.sonchae.aicart.llm.MenuIngredientDraft;
import com.sonchae.aicart.llm.MenuIngredientPrompt.MenuDraft;
import com.sonchae.aicart.mapper.AiCartMapper;
import com.sonchae.aicart.mapper.dto.FitJudgementRow;
import com.sonchae.aicart.mapper.dto.MenuFitRow;
import com.sonchae.aicart.mapper.dto.MenuIngredientRow;
import com.sonchae.aicart.mapper.dto.MenuRow;
import com.sonchae.aicart.mapper.dto.SubstituteRow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * LLM 결과 읽기·쓰기. 트랜잭션은 여기서만 짧게 연다 — LLM 호출(수 초)은 이 밖에서 한다.
 *
 * <p>동시에 같은 메뉴(또는 같은 상품 묶음)를 처음 물은 두 요청은 둘 다 LLM 을 부를 수 있다.
 * 쓰기는 INSERT IGNORE 라 먼저 쓴 답이 남고, 둘 다 쓴 뒤 다시 읽으므로 같은 답을 돌려준다.
 * 메뉴는 두 답의 재료가 다르면 합쳐질 수 있다 (재료 한 줄 한 줄은 각각 맞는 답이다). 잠금을 걸 만큼 드물고 해롭지 않아 두지 않는다.
 */
@Component
@RequiredArgsConstructor
public class AiCartResultStore {

    private static final TypeReference<List<Long>> LONGS = new TypeReference<>() {
    };
    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {
    };

    private final AiCartMapper aiCartMapper;
    private final ObjectMapper objectMapper;

    /** 이 버전으로 만든 재료가 있으면 그것, 없으면 빈 목록 */
    @Transactional(readOnly = true)
    public List<MenuIngredient> findMenuIngredients(String menuKey, String promptVersion) {
        List<MenuIngredientRow> rows = aiCartMapper.findMenuIngredients(menuKey);
        if (rows.isEmpty() || rows.stream().anyMatch(r -> !promptVersion.equals(r.getPromptVersion()))) {
            return List.of();
        }
        return rows.stream().map(this::toDomain).toList();
    }

    @Transactional(readOnly = true)
    public Optional<MenuIngredient> findMenuIngredient(Long id) {
        return aiCartMapper.findMenuIngredientById(id).map(this::toDomain);
    }

    /** 이 버전으로 만든 메뉴 검색어 (같은 음식의 다른 이름·표기). 없으면 빈 목록 */
    @Transactional(readOnly = true)
    public List<String> findMenuKeywords(String menuKey, String promptVersion) {
        return aiCartMapper.findMenu(menuKey)
                .filter(r -> promptVersion.equals(r.getPromptVersion()))
                .map(r -> objectMapper.readValue(r.getNameKeywords(), STRINGS))
                .orElse(List.of());
    }

    /** 추가 재료 하나 (요리의 재료 목록·메뉴 검색어·대신할 상품은 건드리지 않는다). 먼저 쓴 답이 남는다 */
    @Transactional
    public void insertExtraIngredient(String key, String menuName, MenuIngredientDraft d, String promptVersion, String model) {
        aiCartMapper.deleteMenuIngredientsOfOtherVersion(key, promptVersion);
        aiCartMapper.insertMenuIngredientsIgnoringDuplicates(List.of(MenuIngredientRow.forInsert(key, menuName, d.ingredient(), 1,
                json(d.categoryIds()), json(d.nameKeywords()), json(d.features()), json(d.excludes()), d.criteria(),
                d.optional(), d.basic(), promptVersion, model)));
    }

    /** 메뉴 검색어 없이 재료만 (테스트·이전 형식) */
    public void replaceMenuIngredients(String menuKey, String menuName, List<MenuIngredientDraft> drafts,
                                       String promptVersion, String model) {
        replaceMenuIngredients(menuKey, menuName, new MenuDraft(List.of(), drafts), promptVersion, model);
    }

    /** 다른 버전 결과를 지우고 새 결과를 쓴다 (판정은 FK CASCADE 로, 대신할 상품은 칸 id 가 바뀌므로 직접 지운다) */
    @Transactional
    public void replaceMenuIngredients(String menuKey, String menuName, MenuDraft draft, String promptVersion, String model) {
        aiCartMapper.deleteMenuIngredientsOfOtherVersion(menuKey, promptVersion);
        aiCartMapper.deleteMenuOfOtherVersion(menuKey, promptVersion);
        aiCartMapper.deleteSubstitutes(menuKey);
        List<MenuIngredientRow> rows = new ArrayList<>();
        List<MenuIngredientDraft> drafts = draft.ingredients();
        for (int i = 0; i < drafts.size(); i++) {
            MenuIngredientDraft d = drafts.get(i);
            rows.add(MenuIngredientRow.forInsert(menuKey, menuName, d.ingredient(), i + 1, json(d.categoryIds()),
                    json(d.nameKeywords()), json(d.features()), json(d.excludes()), d.criteria(), d.optional(), d.basic(),
                    promptVersion, model));
        }
        aiCartMapper.insertMenuIngredientsIgnoringDuplicates(rows);
        aiCartMapper.insertMenuIgnoringDuplicate(MenuRow.of(menuKey, json(draft.menuKeywords()), promptVersion, model));
    }

    @Transactional(readOnly = true)
    public Map<Long, FitGrade> findFitGrades(Long menuIngredientId, String promptVersion) {
        Map<Long, FitGrade> grades = new LinkedHashMap<>();
        aiCartMapper.findFitJudgements(menuIngredientId, promptVersion).forEach(r -> grades.put(r.getProductId(), r.getGrade()));
        return grades;
    }

    @Transactional
    public void saveFitGrades(Long menuIngredientId, Map<Long, FitGrade> grades, String promptVersion, String model) {
        aiCartMapper.deleteFitJudgementsOfOtherVersion(menuIngredientId, promptVersion);
        if (grades.isEmpty()) {
            return;
        }
        List<FitJudgementRow> rows = grades.entrySet().stream()
                .map(e -> FitJudgementRow.of(menuIngredientId, e.getKey(), e.getValue(), promptVersion, model))
                .toList();
        aiCartMapper.insertFitJudgementsIgnoringDuplicates(rows);
    }

    /** @return 상품 id → 맞음 | 애매 | 아님 + 원래요리 (이 버전으로 확인한 것만) */
    @Transactional(readOnly = true)
    public Map<Long, MenuFitJudgement> findMenuFits(String menuKey, String promptVersion) {
        Map<Long, MenuFitJudgement> fits = new LinkedHashMap<>();
        aiCartMapper.findMenuFits(menuKey, promptVersion).forEach(r -> fits.put(r.getProductId(), r.toJudgement()));
        return fits;
    }

    @Transactional
    public void saveMenuFits(String menuKey, Map<Long, MenuFitJudgement> fits, String promptVersion, String model) {
        aiCartMapper.deleteMenuFitsOfOtherVersion(menuKey, promptVersion);
        if (fits.isEmpty()) {
            return;
        }
        List<MenuFitRow> rows = fits.entrySet().stream()
                .map(e -> MenuFitRow.of(menuKey, e.getKey(), e.getValue(), promptVersion, model))
                .toList();
        aiCartMapper.insertMenuFitsIgnoringDuplicates(rows);
    }

    @Transactional(readOnly = true)
    public Map<Long, Substitute> findSubstitutes(String menuKey, String promptVersion) {
        Map<Long, Substitute> substitutes = new LinkedHashMap<>();
        aiCartMapper.findSubstitutes(menuKey, promptVersion).forEach(r ->
                substitutes.put(r.getProductId(), Substitute.of(r.getKind(), objectMapper.readValue(r.getCovers(), LONGS),
                        objectMapper.readValue(r.getContainedCovers(), LONGS))));
        return substitutes;
    }

    @Transactional
    public void saveSubstitutes(String menuKey, Map<Long, Substitute> substitutes, String promptVersion, String model) {
        aiCartMapper.deleteSubstitutesOfOtherVersion(menuKey, promptVersion);
        if (substitutes.isEmpty()) {
            return;
        }
        List<SubstituteRow> rows = substitutes.entrySet().stream()
                .map(e -> SubstituteRow.of(menuKey, e.getKey(), e.getValue().kind(),
                        json(e.getValue().coveredIngredientIds()), json(e.getValue().containedIngredientIds()), promptVersion, model))
                .toList();
        aiCartMapper.insertSubstitutesIgnoringDuplicates(rows);
    }

    private MenuIngredient toDomain(MenuIngredientRow r) {
        return MenuIngredient.of(r.getId(), r.getMenuName(), r.getIngredient(), r.getSeq(),
                objectMapper.readValue(r.getCategoryIds(), LONGS), objectMapper.readValue(r.getNameKeywords(), STRINGS),
                objectMapper.readValue(r.getFeatures(), STRINGS), objectMapper.readValue(r.getExcludes(), STRINGS),
                r.getCriteria(), Boolean.TRUE.equals(r.getOptional()), Boolean.TRUE.equals(r.getBasic()));
    }

    private String json(Object value) {
        return objectMapper.writeValueAsString(value);
    }
}
