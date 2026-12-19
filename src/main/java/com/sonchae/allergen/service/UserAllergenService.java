package com.sonchae.allergen.service;

import com.sonchae.allergen.controller.dto.request.UserAllergensUpdateRequest;
import com.sonchae.allergen.controller.dto.response.AllergenResponse;
import com.sonchae.allergen.controller.dto.response.UserAllergensResponse;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.mapper.AllergenMapper;
import com.sonchae.allergen.mapper.UserAllergenMapper;
import com.sonchae.global.payload.code.error.AllergenErrorCode;
import com.sonchae.global.payload.code.error.UserErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.user.mapper.UserMapper;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 알레르기 (온보딩·마이페이지). AI 장바구니가 기본 조건으로 읽는다.
 *
 * <p>수정은 목록 통째로 바꾸기다: 선택 화면이 지금 목록을 미리 체크해 보여주고, 체크된 그대로가 새 목록이 된다.
 * 같은 회원이 동시에 두 번 바꾸면 나중에 커밋한 쪽이 남는다 (회원 한 명의 두 화면이라 잠금은 두지 않았다).
 */
@Service
@RequiredArgsConstructor
public class UserAllergenService {

    private final UserAllergenMapper userAllergenMapper;
    private final AllergenMapper allergenMapper;
    private final UserMapper userMapper;

    @Transactional(readOnly = true)
    public UserAllergensResponse get(Long userId) {
        checkUser(userId);
        return toResponse(findAllergens(userId));
    }

    /** @throws GeneralException 없는 알레르기 id (ALLERGEN400-UNKNOWN), 없는 회원 (USER404-NOT_FOUND) */
    @Transactional
    public UserAllergensResponse replace(Long userId, UserAllergensUpdateRequest request) {
        checkUser(userId);
        Set<Long> requested = new LinkedHashSet<>(request.allergenIds());
        Set<Long> known = allergenMapper.findAllAllergens().stream().map(Allergen::getId).collect(Collectors.toSet());
        if (!known.containsAll(requested)) {
            throw new GeneralException(AllergenErrorCode._UNKNOWN_ALLERGEN);
        }
        userAllergenMapper.deleteByUserId(userId);
        if (!requested.isEmpty()) {
            userAllergenMapper.insertAll(userId, requested);
        }
        return toResponse(findAllergens(userId));
    }

    /** 회원이 저장한 알레르기. 다른 기능(AI 장바구니)이 기본 조건으로 쓴다 */
    @Transactional(readOnly = true)
    public List<Allergen> findAllergens(Long userId) {
        return userAllergenMapper.findAllergensByUserId(userId);
    }

    private void checkUser(Long userId) {
        if (userMapper.findById(userId).isEmpty()) {
            throw new GeneralException(UserErrorCode._USER_NOT_FOUND);
        }
    }

    private static UserAllergensResponse toResponse(List<Allergen> allergens) {
        return UserAllergensResponse.from(allergens.stream().map(AllergenResponse::from).toList());
    }
}
