package com.sonchae.allergen.domain;

import com.sonchae.allergen.constants.AllergenKeywordScope;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 사용자가 말한 알레르기 이름을 allergen 으로 바꾼다 (USER 키워드와 공백 빼고 완전히 같아야 한다).
 *
 * <p>부분 일치를 쓰지 않는 이유: "밀크" 가 밀로, "새우깡" 이 새우로 잡히면 안 된다.
 * 못 바꾼 이름은 버리지 않고 unsupported 로 돌려줘 "이건 걸러낼 수 없어요" 라고 알릴 수 있게 한다.
 */
public final class AllergenDictionary {

    private final Map<String, Set<Allergen>> byUserWord; // 묶음 이름("갑각류" → 게·새우)은 여러 개

    private AllergenDictionary(Map<String, Set<Allergen>> byUserWord) {
        this.byUserWord = byUserWord;
    }

    public static AllergenDictionary of(List<Allergen> allergens, List<AllergenKeyword> keywords) {
        Map<Long, Allergen> byId = allergens.stream().collect(Collectors.toMap(Allergen::getId, Function.identity()));
        Map<String, Set<Allergen>> byUserWord = new HashMap<>();
        keywords.stream()
                .filter(k -> k.getScope() == AllergenKeywordScope.USER && byId.containsKey(k.getAllergenId()))
                .forEach(k -> byUserWord.computeIfAbsent(AllergenMatcher.normalize(k.getKeyword()),
                        w -> new LinkedHashSet<>()).add(byId.get(k.getAllergenId())));
        return new AllergenDictionary(byUserWord);
    }

    public Resolution resolve(List<String> words) {
        Set<Allergen> found = new LinkedHashSet<>();
        List<String> unsupported = new ArrayList<>();
        for (String word : words == null ? List.<String>of() : words) {
            String normalized = AllergenMatcher.normalize(word);
            if (normalized.isEmpty()) {
                continue;
            }
            Set<Allergen> matched = byUserWord.get(normalized);
            if (matched == null) {
                unsupported.add(word.strip());
            } else {
                found.addAll(matched);
            }
        }
        return new Resolution(List.copyOf(found), List.copyOf(unsupported));
    }

    /**
     * 사용자 이름 하나가 여러 알레르기에 걸린 묶음 ("갑각류" → 게·새우). 선택 화면의 묶음 버튼과 대화 해석이 같은 표를 쓴다.
     * 알레르기 id 가 작은 것부터, 묶음은 이름 순.
     */
    public List<Group> groups() {
        return byUserWord.entrySet().stream()
                .filter(e -> e.getValue().size() > 1)
                .map(e -> new Group(e.getKey(), e.getValue().stream()
                        .sorted(Comparator.comparing(Allergen::getId)).toList()))
                .sorted(Comparator.comparing(Group::name))
                .toList();
    }

    /** @param name 사용자 이름 (공백 뺀 형태) */
    public record Group(String name, List<Allergen> allergens) {
    }

    /**
     * @param allergens   거를 알레르기 (중복 없음)
     * @param unsupported 23종에 없어 거를 수 없는 이름 (사용자가 쓴 그대로)
     */
    public record Resolution(List<Allergen> allergens, List<String> unsupported) {

        /** 이미 23종으로 고른 알레르기 (회원이 저장한 것). 못 바꾼 이름이 없다 */
        public static Resolution of(List<Allergen> allergens) {
            return new Resolution(List.copyOf(allergens), List.of());
        }

        public Set<Long> allergenIds() {
            return allergens.stream().map(Allergen::getId).collect(Collectors.toSet());
        }

        /** 표시 의무가 없어 원재료로만 거르는 알레르기 이름 */
        public List<String> rawOnlyNames() {
            return allergens.stream().filter(a -> !a.isLabelRequired()).map(Allergen::getName).toList();
        }

        public boolean isEmpty() {
            return allergens.isEmpty();
        }
    }
}
