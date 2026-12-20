package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.AllergySource;
import com.sonchae.aicart.domain.AllergyFilter;
import com.sonchae.aicart.domain.Draft;
import com.sonchae.aicart.domain.AppliedAllergies;
import com.sonchae.allergen.domain.AllergenDictionary;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import com.sonchae.allergen.domain.AllergenKeyword;
import com.sonchae.allergen.domain.AllergenMatcher;
import com.sonchae.allergen.mapper.AllergenMapper;
import com.sonchae.allergen.service.UserAllergenService;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * AI 장바구니가 상품을 거를 알레르기. 재료 후보와 대신할 상품이 같은 규칙을 쓰도록 한 곳에서 정한다.
 * requested 가 null 이면 회원이 저장한 알레르기, 아니면 그것만 (빈 목록이면 알레르기 없이).
 */
@Service
@RequiredArgsConstructor
public class AiCartAllergyService {

    private final AllergenMapper allergenMapper;
    private final UserAllergenService userAllergenService;

    public AppliedAllergies resolve(Long userId, List<String> requested) {
        List<AllergenKeyword> keywords = allergenMapper.findAllKeywords();
        AllergySource source = requested == null ? AllergySource.SAVED : AllergySource.REQUEST;
        Resolution resolution = source == AllergySource.SAVED
                ? Resolution.of(userAllergenService.findAllergens(userId))
                : AllergenDictionary.of(allergenMapper.findAllAllergens(), keywords).resolve(requested);
        return AppliedAllergies.of(source, resolution, AllergyFilter.of(resolution, AllergenMatcher.from(keywords)));
    }

    /** 초안이 들고 있는 "이 대화의 알레르기" (알레르기 id) 로 거르기 */
    public AllergyFilter filterOf(Set<Long> allergenIds) {
        return AllergyFilter.of(allergenIds, AllergenMatcher.from(allergenMapper.findAllKeywords()));
    }

    /** 초안용: 이 대화의 알레르기 + 사용자가 표시 없음을 직접 확인한 상품 */
    public AllergyFilter filterOf(Draft draft) {
        return filterOf(draft.allergenIds()).withConfirmed(draft.confirmedProductIds());
    }
}
