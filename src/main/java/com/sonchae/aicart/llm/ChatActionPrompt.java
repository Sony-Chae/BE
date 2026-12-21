package com.sonchae.aicart.llm;

import com.sonchae.aicart.constants.ChatActionType;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.domain.ChatAction;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * 대화 동작 고르기 프롬프트와 답 검증. LLM 은 서버가 할 수 있는 동작과 그 대상 이름만 고르고, 장바구니와 맞춰 보는 건
 * {@link com.sonchae.aicart.domain.ChatPlan} 이 한다. 답 문장은 화면이 처리 결과로 만든다.
 *
 * <p>사용자 메시지에 지금 장바구니의 재료 이름 목록을 붙인다 (상품 정보는 보내지 않는다 — 재료 이름만 있으면 고를 수 있다).
 * 첫 요청의 조건도 같은 프롬프트로 고른다.
 */
public final class ChatActionPrompt {

    /**
     * v2 (2026-12-21): "~ 빠진 김치찌개" 가 넣기로, "~ 들어간" 이 빼기로 읽히던 문제. 목록 표시 "(빠짐)" 과 넣기 정의의
     * "빠진 재료" 가 사용자 말의 "빠진" 과 겹쳤다. 표시를 "(안 담음)" 으로 바꾸고 넣기·빼기를 사용자 말의 방향으로 정의했다
     */
    public static final String VERSION = "chat-action-v3";
    /** v3 (2026-12-21): 열량 낮게 켜기·끄기 (LOW_CALORIE·NORMAL_CALORIE). 첫 요청의 조건에서도 LOW_CALORIE 를 고른다 */
    public static final String TEMPLATE = "prompts/ai-cart/chat-action-v3.txt";
    public static final int MAX_TOKENS = 300;
    /** 메시지마다 부르는 호출이라 싼 모델 (사용자 말 해석과 같음) */
    public static final String MODEL = RequestInterpretationPrompt.MODEL;

    private static final int MAX_ACTIONS = 10;
    private static final int MAX_TARGETS = 20;
    private static final int MAX_TARGET_LENGTH = 30;

    private ChatActionPrompt() {
    }

    /** 장바구니가 있을 때: 요리마다 재료 목록 (안 담은 칸·집에 있는 칸 표시) + 사용자 말 */
    public static String user(DraftView view, String message) {
        return "지금 장바구니의 재료\n" + ingredients(view) + "\n사용자: " + message.strip();
    }

    /**
     * 첫 요청의 조건: 장바구니를 꾸리기 전, 요리마다 재료 목록 + 사용자가 한 말 전체.
     * 조건만 잘라 주면 ("돼지고기 들어간") 요리 이름이 빠져 방향을 잘못 읽는다 (2026-12-21)
     */
    public static String userBeforeCart(DraftView view, String message) {
        return "장바구니를 꾸리기 전이다. 요리의 재료\n" + ingredients(view) + "\n사용자: " + message.strip();
    }

    private static String ingredients(DraftView view) {
        return view.menus().stream()
                .map(m -> "- " + m.menuName() + ": " + m.slots().stream().map(s -> s.ingredient() + mark(s.state()))
                        .collect(Collectors.joining(", ")))
                .collect(Collectors.joining("\n"));
    }

    private static String mark(SlotState state) {
        return switch (state) {
            case OFF, EXCLUDED -> "(안 담음)";
            case HOME -> "(집에 있음)";
            default -> "";
        };
    }

    /** 모르는 동작은 버린다. @throws GeneralException 답에 JSON 객체가 없을 때 (_LLM_UNAVAILABLE) */
    public static List<ChatAction> parse(String reply) {
        JsonNode root = LlmJson.readObject(reply);
        JsonNode array = root.get("actions");
        if (array == null || !array.isArray()) {
            return List.of();
        }
        List<ChatAction> actions = new ArrayList<>();
        for (JsonNode node : array) {
            JsonNode typeNode = node.get("type");
            String name = typeNode != null && typeNode.isString() ? typeNode.asString().strip() : "";
            ChatActionType type = Arrays.stream(ChatActionType.values()).filter(t -> t.name().equals(name)).findFirst().orElse(null);
            if (type == null) {
                continue;
            }
            List<String> targets = targets(node.get("targets"));
            boolean needsTarget = type.onIngredient() && type != ChatActionType.ALTERNATIVES && type != ChatActionType.BY_INGREDIENT
                    || type == ChatActionType.ALLERGY || type == ChatActionType.NEW_MENU;
            if (needsTarget && targets.isEmpty()) {
                continue;
            }
            JsonNode unsure = node.get("unsure");
            actions.add(ChatAction.of(type, targets, unsure != null && unsure.isBoolean() && unsure.asBoolean()));
        }
        return actions.stream().limit(MAX_ACTIONS).toList();
    }

    private static List<String> targets(JsonNode array) {
        if (array == null || !array.isArray()) {
            return List.of();
        }
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        List<String> out = new ArrayList<>();
        for (JsonNode v : array) {
            if (!v.isString()) {
                continue;
            }
            String s = v.asString().strip();
            if (!s.isEmpty() && s.length() <= MAX_TARGET_LENGTH && seen.add(s.replaceAll("\\s+", ""))) {
                out.add(s);
            }
        }
        return out.stream().limit(MAX_TARGETS).toList();
    }
}
