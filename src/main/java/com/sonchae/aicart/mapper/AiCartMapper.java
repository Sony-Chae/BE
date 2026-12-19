package com.sonchae.aicart.mapper;

import com.sonchae.aicart.mapper.dto.CategoryExampleRow;
import com.sonchae.aicart.mapper.dto.FitJudgementRow;
import com.sonchae.aicart.mapper.dto.MenuFitRow;
import com.sonchae.aicart.mapper.dto.MenuIngredientRow;
import com.sonchae.aicart.mapper.dto.MenuRow;
import com.sonchae.aicart.mapper.dto.SubstituteProductRow;
import com.sonchae.aicart.mapper.dto.SubstituteRow;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** AI 장바구니 LLM 결과 (ai_menu, ai_menu_ingredient, ai_fit_judgement, ai_substitute) 와 프롬프트용 상품 읽기 */
@Mapper
public interface AiCartMapper {

    /** 소분류마다 이름이 짧은 상품 limit 개 (id 순) */
    List<CategoryExampleRow> findCategoryExamples(@Param("limit") int limit);

    List<MenuIngredientRow> findMenuIngredients(@Param("menuKey") String menuKey);

    Optional<MenuIngredientRow> findMenuIngredientById(@Param("id") Long id);

    int deleteMenuIngredientsOfOtherVersion(@Param("menuKey") String menuKey, @Param("promptVersion") String promptVersion);

    /** 이미 같은 (메뉴, 재료) 가 있으면 건너뛴다 — 동시에 처음 물은 두 요청 중 먼저 쓴 쪽이 남는다 */
    int insertMenuIngredientsIgnoringDuplicates(@Param("rows") List<MenuIngredientRow> rows);

    Optional<MenuRow> findMenu(@Param("menuKey") String menuKey);

    int deleteMenuOfOtherVersion(@Param("menuKey") String menuKey, @Param("promptVersion") String promptVersion);

    /** 이미 같은 메뉴가 있으면 건너뛴다 (재료와 같이 먼저 쓴 쪽이 남는다) */
    int insertMenuIgnoringDuplicate(@Param("row") MenuRow row);

    List<FitJudgementRow> findFitJudgements(@Param("menuIngredientId") Long menuIngredientId,
                                            @Param("promptVersion") String promptVersion);

    int deleteFitJudgementsOfOtherVersion(@Param("menuIngredientId") Long menuIngredientId,
                                          @Param("promptVersion") String promptVersion);

    /** 이미 판정한 상품은 건너뛴다 (먼저 쓴 판정이 남는다) */
    int insertFitJudgementsIgnoringDuplicates(@Param("rows") List<FitJudgementRow> rows);

    /** 이름(공백 제거)에 words 중 하나가 든 상품. 이름 짧은 순 → id 순. 재고는 보지 않는다 (판정은 재고와 관계없이 저장) */
    List<SubstituteProductRow> findProductsNamedWith(@Param("words") List<String> words,
                                                     @Param("categoryIds") Collection<Long> categoryIds,
                                                     @Param("limit") int limit);

    List<MenuFitRow> findMenuFits(@Param("menuKey") String menuKey, @Param("promptVersion") String promptVersion);

    int deleteMenuFitsOfOtherVersion(@Param("menuKey") String menuKey, @Param("promptVersion") String promptVersion);

    /** 이미 확인한 상품은 건너뛴다 (먼저 쓴 판정이 남는다) */
    int insertMenuFitsIgnoringDuplicates(@Param("rows") List<MenuFitRow> rows);

    List<SubstituteRow> findSubstitutes(@Param("menuKey") String menuKey, @Param("promptVersion") String promptVersion);

    int deleteSubstitutesOfOtherVersion(@Param("menuKey") String menuKey, @Param("promptVersion") String promptVersion);

    /** 재료가 다시 만들어질 때 (칸 id 가 바뀐다) */
    int deleteSubstitutes(@Param("menuKey") String menuKey);

    /** 이미 판정한 상품은 건너뛴다 (먼저 쓴 판정이 남는다) */
    int insertSubstitutesIgnoringDuplicates(@Param("rows") List<SubstituteRow> rows);
}
