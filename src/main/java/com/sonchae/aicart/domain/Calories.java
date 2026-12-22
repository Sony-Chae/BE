package com.sonchae.aicart.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 영양성분 글에서 100g(ml)당 열량을 뽑고, 열량이 낮은 상품을 앞세운다 ("다이어트 중" 조건, 후보 화면의 열량 표시).
 *
 * <p>영양성분은 HACCP 원본의 자유 글이라 기준이 상품마다 다르다 ("1회 제공량 30g … 열량 55kcal", "100g당 230kcal",
 * "총 내용량 350mL/170kcal"). 적힌 숫자를 그대로 비교하면 틀리므로 기준량을 함께 읽어 100g(ml)당으로 맞춘다.
 * 기준량을 못 읽으면 값을 만들지 않는다 (null) — 틀린 숫자로 비교하느니 비교하지 않는다.
 * 2026-12-21 덤프: 영양성분이 있는 8,979개 중 7,772개 (87%) 에서 뽑힌다.
 *
 * <p>기준량 읽는 순서
 * <ol>
 *   <li>열량 숫자 바로 앞 (60자 안) 의 "○○g당" — "1봉(97.4g)당 355kcal", "50g당 … 열량 70kcal"</li>
 *   <li>열량 앞의 "100g당·100ml 기준·per 100g"</li>
 *   <li>"1회 제공량 ○○g"</li>
 *   <li>"총 내용량 ○○g"</li>
 * </ol>
 */
public final class Calories {

    private static final String NUMBER = "([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+(?:\\.[0-9]+)?)";
    private static final String UNIT = "(kg|g|ml|㎖|l)";
    private static final Pattern KCAL = Pattern.compile(NUMBER + "\\s*kcal", Pattern.CASE_INSENSITIVE);
    private static final Pattern NEAR = Pattern.compile(NUMBER + "\\s*" + UNIT + "\\s*\\)?\\s*당", Pattern.CASE_INSENSITIVE);
    private static final Pattern PER_100 = Pattern.compile(
            "100\\s*(?:g|ml|㎖)\\s*\\)?\\s*(?:당|기준|에)|per\\s*100\\s*(?:g|ml)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SERVING = Pattern.compile(
            "1\\s*회\\s*(?:제공량|분량|섭취량).{0,25}?" + NUMBER + "\\s*" + UNIT + "(?![a-z가-힣])", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOTAL = Pattern.compile(
            "총\\s*내용량.{0,12}?" + NUMBER + "\\s*" + UNIT + "(?![a-z가-힣])", Pattern.CASE_INSENSITIVE);
    private static final int NEAR_WINDOW = 60;
    /** 지방만으로 된 식품이 100g당 900kcal. 넘으면 기준량을 잘못 읽은 것 */
    private static final double MAX_PER_100 = 900;

    private Calories() {
    }

    /** 100g(ml)당 열량 (kcal, 반올림). 열량이나 기준량을 못 읽으면 null */
    public static Integer per100(String nutrient) {
        if (nutrient == null || nutrient.isBlank()) {
            return null;
        }
        Matcher kcal = KCAL.matcher(nutrient);
        if (!kcal.find()) {
            return null;
        }
        String head = nutrient.substring(0, kcal.start());
        Double basis = nearBasis(head);
        if (basis == null && PER_100.matcher(head).find()) {
            basis = 100.0;
        }
        if (basis == null) {
            basis = firstAmount(SERVING, nutrient);
        }
        if (basis == null) {
            basis = firstAmount(TOTAL, nutrient);
        }
        if (basis == null || basis <= 0) {
            return null;
        }
        double value = number(kcal.group(1)) / basis * 100;
        return value >= 0 && value <= MAX_PER_100 ? (int) Math.round(value) : null;
    }

    /**
     * 열량을 확인할 수 있는 상품을 앞에, 그 안에서는 100g당 열량이 낮은 순으로 세운다 (같으면 원래 순서).
     * 열량 표시가 없는 상품은 원래 순서대로 뒤에 둔다 — 다이어트 중인데 열량을 모르는 상품을 먼저 권하지 않는다
     * (2026-12-22: 예전엔 표시 없는 상품을 제자리에 둬서, 맨 앞 상품에 표시가 없으면 아무것도 바뀌지 않았다).
     * 열량을 아는 상품이 하나도 없으면 그대로다.
     *
     * @param tier 서로 바꿔 담아도 되는 상품 (같은 재료에 맞는 상품들 등), 원래 순서
     */
    public static <T> List<T> preferLower(List<T> tier, Function<T, Integer> kcalPer100) {
        List<T> known = tier.stream().filter(t -> kcalPer100.apply(t) != null)
                .sorted(Comparator.comparing(kcalPer100)).toList();
        if (known.isEmpty()) {
            return tier;
        }
        List<T> result = new ArrayList<>(known);
        tier.stream().filter(t -> kcalPer100.apply(t) == null).forEach(result::add);
        return result;
    }

    private static Double nearBasis(String head) {
        String window = head.length() > NEAR_WINDOW ? head.substring(head.length() - NEAR_WINDOW) : head;
        Matcher m = NEAR.matcher(window);
        Double last = null;
        while (m.find()) {
            last = amount(m);
        }
        return last;
    }

    private static Double firstAmount(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? amount(m) : null;
    }

    private static double amount(Matcher m) {
        String unit = m.group(2).toLowerCase();
        return number(m.group(1)) * (unit.equals("kg") || unit.equals("l") ? 1000 : 1);
    }

    private static double number(String s) {
        return Double.parseDouble(s.replace(",", ""));
    }
}
