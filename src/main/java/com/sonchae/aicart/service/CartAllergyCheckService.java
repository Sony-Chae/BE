package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.controller.dto.response.CartAllergyCheckResponse;
import com.sonchae.aicart.controller.dto.response.CartAllergyItemResponse;
import com.sonchae.aicart.controller.dto.response.CartAllergyMatchResponse;
import com.sonchae.aicart.domain.AllergyFilter;
import com.sonchae.aicart.domain.AppliedAllergies;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.ProductAllergen;
import com.sonchae.cart.mapper.CartItemMapper;
import com.sonchae.cart.mapper.dto.CartItemAllergyRow;
import java.util.LinkedHashMap;
import com.sonchae.allergen.mapper.AllergenMapper;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 장바구니를 저장한 알레르기로 검사한다 (시나리오 2). AI 장보기 후보 거르기와 같은 판정 ({@link AllergyFilter}) 이고
 * LLM 은 부르지 않는다. 판정과 근거까지만 돌려주고, 다른 상품으로 바꾸기는 장바구니 화면에서 한다 (2026-12-21 사용자 결정).
 */
@Service
@RequiredArgsConstructor
public class CartAllergyCheckService {

    private final AiCartAllergyService allergyService;
    private final CartItemMapper cartItemMapper;
    private final AllergenMapper allergenMapper;

    @Transactional(readOnly = true)
    public CartAllergyCheckResponse check(Long userId, List<Long> cartItemIds, List<Long> allergenIds) {
        // 고른 상품만 (없으면 전부). 내 장바구니에서 읽은 뒤 거르므로 남의 id 는 자연히 빠진다
        Set<Long> only = cartItemIds == null || cartItemIds.isEmpty() ? null : Set.copyOf(cartItemIds);
        // 기준: 고른 알레르기 (이 검사에만, 저장하지 않는다). 없으면 내 정보에 저장한 알레르기
        List<Allergen> allergens = allergenIds == null || allergenIds.isEmpty()
                ? allergyService.resolve(userId, null).resolution().allergens()
                : allergenMapper.findAllAllergens().stream().filter(a -> allergenIds.contains(a.getId())).toList();
        Map<Long, String> names = allergens.stream()
                .collect(Collectors.toMap(Allergen::getId, Allergen::getName, (a, b) -> a, LinkedHashMap::new));
        AllergyFilter filter = allergyService.filterOf(names.keySet());
        List<CartAllergyItemResponse> items = cartItemMapper.findAllergyInfoByUserId(userId).stream()
                .filter(row -> only == null || only.contains(row.cartItemId()))
                .map(row -> judge(filter, names, row))
                .toList();
        return CartAllergyCheckResponse.of(List.copyOf(names.values()), items);
    }

    private static CartAllergyItemResponse judge(AllergyFilter filter, Map<Long, String> names, CartItemAllergyRow row) {
        AllergyVerdict verdict = filter.judge(row.productId(), row.allergy(), row.rawMaterials());
        List<CartAllergyMatchResponse> matches = verdict != AllergyVerdict.PRESENT ? List.of()
                : filter.matches(row.productId(), row.allergy(), row.rawMaterials()).stream()
                        .collect(Collectors.toMap(ProductAllergen::getAllergenId, Function.identity(), (a, b) -> a,
                                LinkedHashMap::new)) // 알레르기 하나에 근거 하나 (표시가 먼저)
                        .values().stream()
                        .map(m -> CartAllergyMatchResponse.of(names.get(m.getAllergenId()), m.getSource(), m.getMatchedKeyword()))
                        .toList();
        return CartAllergyItemResponse.of(row, verdict, matches);
    }
}
