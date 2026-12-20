package com.sonchae.aicart.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.aicart.domain.SlotCover.Option;
import com.sonchae.aicart.domain.SlotCover.Result;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class SlotCoverTest {

    // 칸 id: 1 된장, 2 고춧가루, 3 마늘, 4 두부, 5 애호박, 6 양파
    private static final List<Long> DOENJANG_SLOTS = List.of(1L, 2L, 3L, 4L, 5L, 6L);

    /** 칸마다 단일 재료 하나 (상품 id = 칸 id + 100) */
    private static List<Option> singles(List<Long> slots) {
        return slots.stream().map(s -> Option.of(s + 100, Set.of(s), 0)).toList();
    }

    private static List<Option> with(List<Option> head, List<Option> tail) {
        List<Option> all = new ArrayList<>(head);
        all.addAll(tail);
        return all;
    }

    private static List<Long> productIds(Result result) {
        return result.chosen().stream().map(Option::productId).toList();
    }

    @Test
    void 상품_수가_같으면_이미_덮인_칸과_덜_겹치는_쪽을_고른다() {
        // 고정한 양념이 1·2·3 을 덮고 4 (고추장) 만 비었다. 4 를 덮는 1개짜리가 둘: 1~4 소스 (먼저 들어옴), 고추장 단일
        Option pinnedSauce = Option.of(20L, Set.of(1L, 2L, 3L), 0);
        Option bigSauce = Option.of(10L, Set.of(1L, 2L, 3L, 4L), 0);
        Option gochujang = Option.of(104L, Set.of(4L), 0);

        Result result = SlotCover.solve(List.of(1L, 2L, 3L, 4L), List.of(pinnedSauce), List.of(bigSauce, gochujang));

        assertThat(productIds(result)).containsExactly(20L, 104L);
    }

    @Test
    void 완제품이_있으면_그것_하나로_덮는다() {
        Option readyMeal = Option.of(1L, Set.copyOf(DOENJANG_SLOTS), 0);

        Result result = SlotCover.solve(DOENJANG_SLOTS, List.of(), with(singles(DOENJANG_SLOTS), List.of(readyMeal)));

        assertThat(productIds(result)).containsExactly(1L);
        assertThat(result.uncoveredSlotIds()).isEmpty();
    }

    @Test
    void 완제품이_없으면_일부와_단일_재료로_가장_적게_덮는다() {
        // 부대찌개 모양: 양념 (고추장·고춧가루·마늘), 모듬햄 (햄·소시지), 나머지 칸은 단일
        List<Long> slots = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L);
        Option sauce = Option.of(10L, Set.of(1L, 2L, 3L), 0);
        Option hamMix = Option.of(11L, Set.of(4L, 5L), 0);

        Result result = SlotCover.solve(slots, List.of(), with(List.of(sauce, hamMix), singles(slots)));

        assertThat(productIds(result)).containsExactlyInAnyOrder(10L, 11L, 106L, 107L);
    }

    @Test
    void 큰_상품부터_고르는_탐욕이_지는_경우에도_가장_적은_조합을_찾는다() {
        // 탐욕: A(4칸) 를 먼저 고르면 5·6 칸을 따로 사서 3개. 최소는 B + C 2개
        Option a = Option.of(10L, Set.of(1L, 2L, 3L, 4L), 0);
        Option b = Option.of(11L, Set.of(1L, 2L, 5L), 0);
        Option c = Option.of(12L, Set.of(3L, 4L, 6L), 0);

        Result result = SlotCover.solve(DOENJANG_SLOTS, List.of(), with(List.of(a, b, c), singles(DOENJANG_SLOTS)));

        assertThat(productIds(result)).containsExactlyInAnyOrder(11L, 12L);
    }

    @Test
    void 같은_칸을_대신하는_양념은_둘을_고르지_않는다() {
        Option sauceA = Option.of(10L, Set.of(1L, 2L, 3L), 0);
        Option sauceB = Option.of(11L, Set.of(1L, 2L, 3L), 0);

        Result result = SlotCover.solve(DOENJANG_SLOTS, List.of(), with(List.of(sauceA, sauceB), singles(DOENJANG_SLOTS)));

        assertThat(productIds(result)).containsExactly(10L, 104L, 105L, 106L);
    }

    @Test
    void 한_칸이_겹쳐도_다른_칸을_더_덮으면_같이_고른다() {
        // 카레 소스 (카레·양파·고기) + 채소 묶음 (감자·당근·양파). 양파가 겹친다
        List<Long> slots = List.of(1L, 2L, 3L, 4L, 5L, 6L);
        Option curry = Option.of(10L, Set.of(1L, 2L, 3L), 0);
        Option vegetables = Option.of(11L, Set.of(4L, 5L, 2L), 0);

        Result result = SlotCover.solve(slots, List.of(), with(List.of(curry, vegetables), singles(slots)));

        assertThat(productIds(result)).containsExactly(10L, 11L, 106L);
    }

    @Test
    void 고정한_상품은_그대로_두고_그_칸은_다시_덮지_않는다() {
        // 사용자가 두부 칸에 고른 상품. 완제품이 있어도 고정한 상품은 빠지지 않는다
        Option pinnedTofu = Option.of(50L, Set.of(4L), 0);
        Option readyMeal = Option.of(1L, Set.copyOf(DOENJANG_SLOTS), 0);
        Option sauce = Option.of(10L, Set.of(1L, 2L, 3L), 0);

        Result result = SlotCover.solve(DOENJANG_SLOTS, List.of(pinnedTofu),
                with(List.of(readyMeal, sauce), singles(DOENJANG_SLOTS)));

        assertThat(productIds(result)).startsWith(50L).doesNotContain(104L);
        assertThat(productIds(result)).containsExactly(50L, 1L);
    }

    @Test
    void 어떤_상품으로도_덮을_수_없는_칸은_따로_돌려준다() {
        // 애호박(5) 칸은 후보가 없다
        List<Option> options = singles(List.of(1L, 2L, 3L, 4L, 6L));

        Result result = SlotCover.solve(DOENJANG_SLOTS, List.of(), options);

        assertThat(result.uncoveredSlotIds()).containsExactly(5L);
        assertThat(productIds(result)).containsExactly(101L, 102L, 103L, 104L, 106L);
    }

    @Test
    void 덮을_대상_밖의_칸은_무시한다() {
        // 마늘(3) 은 집에 있어 대상에서 뺐다. 양념이 마늘까지 대신해도 고를 수 있다
        List<Long> slots = List.of(1L, 2L, 4L);
        Option sauce = Option.of(10L, Set.of(1L, 2L, 3L), 0);

        Result result = SlotCover.solve(slots, List.of(), with(List.of(sauce), singles(slots)));

        assertThat(productIds(result)).containsExactly(10L, 104L);
    }

    @Test
    void 상품_수가_같으면_비용이_작은_쪽을_고른다() {
        Option expensive = Option.of(10L, Set.of(1L, 2L, 3L), 9000);
        Option cheap = Option.of(11L, Set.of(1L, 2L, 3L), 3000);

        Result result = SlotCover.solve(List.of(1L, 2L, 3L), List.of(), List.of(expensive, cheap));

        assertThat(productIds(result)).containsExactly(11L);
    }

    @Test
    void 상품_수와_비용이_같으면_입력_순서가_앞선_후보_위주로_고른다() {
        // 호출하는 쪽이 선호 순서로 넘긴다 (칸마다 대표 → 함량 → 이름 짧은 순)
        Option first = Option.of(20L, Set.of(1L, 2L), 0);
        Option second = Option.of(10L, Set.of(1L, 2L), 0);

        Result result = SlotCover.solve(List.of(1L, 2L), List.of(), List.of(first, second));
        Result again = SlotCover.solve(List.of(1L, 2L), List.of(), List.of(first, second));

        assertThat(productIds(result)).containsExactly(20L);
        assertThat(again).isEqualTo(result);
    }

    @Test
    void 칸이_20개를_넘으면_거절한다() {
        List<Long> slots = LongStream.rangeClosed(1, 21).boxed().toList();

        assertThatThrownBy(() -> SlotCover.solve(slots, List.of(), singles(slots)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
