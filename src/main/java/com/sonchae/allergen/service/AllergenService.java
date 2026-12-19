package com.sonchae.allergen.service;

import com.sonchae.allergen.controller.dto.response.AllergenGroupResponse;
import com.sonchae.allergen.controller.dto.response.AllergenResponse;
import com.sonchae.allergen.controller.dto.response.AllergensResponse;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenDictionary;
import com.sonchae.allergen.mapper.AllergenMapper;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AllergenService {

    private final AllergenMapper allergenMapper;

    /** 선택 화면용: 23종 + 묶음 (사용자 이름 하나가 여러 알레르기에 걸린 것) */
    @Transactional(readOnly = true)
    public AllergensResponse getAllergens() {
        List<Allergen> allergens = allergenMapper.findAllAllergens().stream()
                .sorted(Comparator.comparing(Allergen::getId))
                .toList();
        List<AllergenGroupResponse> groups = AllergenDictionary.of(allergens, allergenMapper.findAllKeywords()).groups()
                .stream().map(AllergenGroupResponse::from).toList();
        return AllergensResponse.of(allergens.stream().map(AllergenResponse::from).toList(), groups);
    }
}
