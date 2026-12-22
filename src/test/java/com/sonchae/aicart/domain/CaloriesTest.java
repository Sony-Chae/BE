package com.sonchae.aicart.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CaloriesTest {

    @Test
    @DisplayName("기준량을 함께 읽어 100g당으로 맞춘다")
    void per100() {
        assertThat(Calories.per100("1회제공량30g/총 3.5회제공량(100g) 열량:55kcal, 탄수화물:1g")).isEqualTo(183);
        assertThat(Calories.per100("1회 제공량:1/2봉(40g) 총 4회제공량(160g) 1회 제공량 당 함량 열량 25kcal")).isEqualTo(63);
        assertThat(Calories.per100("총 내용량 300g 100g당 484kcal <100g당 1일영양성분 기준치에 대한 비율>")).isEqualTo(484);
        assertThat(Calories.per100("총 내용량389.6g(97.4×4봉)1봉(97.4g)당 355kcal 1봉당")).isEqualTo(364);
        assertThat(Calories.per100("총 제공량 1,000g(50g*20회 제공량),50g당,1일 영양성분 기준치에 대한 비율,열량 70 kcal")).isEqualTo(140);
        assertThat(Calories.per100("총 내용량 350mL/170kcal 나트륨35mg")).isEqualTo(49);
        assertThat(Calories.per100("총 내용량 1.5L 100ml당 30kcal")).isEqualTo(30);
        assertThat(Calories.per100("1회 제공량 : 1병 (340ml) 1회 제공량당 함량 : 열량 0kcal")).isZero();
    }

    @Test
    @DisplayName("열량이나 기준량을 못 읽으면 값이 없다")
    void 못_읽으면_없음() {
        assertThat(Calories.per100(null)).isNull();
        assertThat(Calories.per100("열량 50kcal,탄수화물7g (2%), 당류2g")).isNull();
        assertThat(Calories.per100("나트륨 10mg, 탄수화물 3g")).isNull();
        assertThat(Calories.per100("1회 제공량 1g 열량 500kcal")).isNull(); // 100g당 50,000kcal: 기준량을 잘못 읽은 것
    }

    @Test
    @DisplayName("열량을 아는 상품을 앞에 낮은 순으로. 열량이 없는 상품은 뒤로")
    void preferLower() {
        Map<String, Integer> kcal = Map.of("a", 300, "c", 100, "d", 200);
        assertThat(Calories.preferLower(List.of("a", "b", "c", "d"), kcal::get)).containsExactly("c", "d", "a", "b");
        assertThat(Calories.preferLower(List.of("b", "a", "c"), kcal::get)).containsExactly("c", "a", "b"); // 맨 앞에 열량이 없어도 아는 상품이 앞으로
        assertThat(Calories.preferLower(List.of("b", "a"), kcal::get)).containsExactly("a", "b");           // 아는 상품이 하나뿐이어도
        assertThat(Calories.preferLower(List.of("b", "e"), kcal::get)).containsExactly("b", "e");           // 아는 상품이 없으면 그대로
    }
}
