package com.sonchae.aicart.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 칸 채우기: 메뉴의 재료 칸을 가장 적은 상품으로 덮는다 (집합 덮기, docs/ai-cart-design.md "칸 채우기").
 * <p>
 * 덮은 칸을 비트로 나타내는 DP 로 정확한 최적해를 구한다. 비교 순서는 상품 수 → 겹친 칸 수 → 비용 합 → 후보 번호 합
 * (입력 순서가 앞선 후보 위주). 완제품은 모든 칸을 덮는 상품 하나라 따로 규칙 없이 가장 먼저 뽑힌다. 상품끼리 칸이 겹쳐도 된다.
 * <p>
 * 겹친 칸 수: 고른 상품이 이미 덮인 칸 (고정 상품·먼저 고른 상품) 을 몇 칸 다시 덮는가. 고정 상품이 있으면 상품 수가 같은 답이
 * 여럿일 수 있다 (고추장 칸 하나에 "고추장" 과 "양파·고춧가루·다진마늘·고추장 소스" 가 모두 1개). 이때 덜 겹치는 쪽을 고른다
 * (2026-12-20: 고정한 양념과 같은 칸을 덮는 소스가 함께 담기던 문제).
 * <p>
 * 후보를 거르는 일 (알레르기·품절, 직접 칸이면 단일 재료만, 완제품 빼기) 은 부르는 쪽이 한다. 여기는 계산만 한다.
 */
public final class SlotCover {

    /** 2^20 칸 상태. 메뉴의 필수 칸은 14개 안팎이다 */
    static final int MAX_SLOTS = 20;

    private static final int UNREACHED = Integer.MAX_VALUE;

    private SlotCover() {
    }

    /**
     * 후보 상품 하나.
     *
     * @param coveredSlotIds 이 상품이 덮는 칸 (ai_menu_ingredient.id). 덮을 대상 밖의 칸은 무시한다
     * @param cost           상품 수가 같을 때 비교하는 값. 작을수록 먼저 (지금은 0, 예산 기능 때 가격)
     */
    public record Option(Long productId, Set<Long> coveredSlotIds, long cost) {

        public static Option of(Long productId, Set<Long> coveredSlotIds, long cost) {
            return new Option(productId, Set.copyOf(coveredSlotIds), cost);
        }
    }

    /**
     * @param chosen           고정한 상품 (넘긴 순서) 다음에 고른 상품 (후보 입력 순서)
     * @param uncoveredSlotIds 어떤 상품으로도 덮을 수 없는 칸 (넘긴 칸 순서). "없음" 으로 보여준다
     */
    public record Result(List<Option> chosen, List<Long> uncoveredSlotIds) {

        public static Result of(List<Option> chosen, List<Long> uncoveredSlotIds) {
            return new Result(List.copyOf(chosen), List.copyOf(uncoveredSlotIds));
        }
    }

    /**
     * @param slotIds 덮을 칸 (집에 있음·취향 칸은 부르는 쪽이 뺀다)
     * @param fixed   사용자가 고정한 상품. 결과에 그대로 들어가고 그 칸은 다시 덮지 않는다
     * @param options 고를 후보. 선호 순서로 넘긴다 (같은 상품 수·비용이면 후보 번호 합이 작은 쪽)
     */
    public static Result solve(List<Long> slotIds, List<Option> fixed, List<Option> options) {
        List<Long> slots = slotIds.stream().distinct().toList();
        if (slots.size() > MAX_SLOTS) {
            throw new IllegalArgumentException("칸이 너무 많다: " + slots.size() + " (최대 " + MAX_SLOTS + ")");
        }
        Map<Long, Integer> bitOf = new HashMap<>();
        for (int i = 0; i < slots.size(); i++) {
            bitOf.put(slots.get(i), i);
        }

        int start = 0;
        for (Option option : fixed) {
            start |= maskOf(option, bitOf);
        }
        int[] masks = options.stream().mapToInt(option -> maskOf(option, bitOf)).toArray();
        int target = start;
        for (int mask : masks) {
            target |= mask;
        }

        Table table = Table.fill(start, target, masks, options);

        List<Option> chosen = new ArrayList<>(fixed);
        for (int index : table.pathTo(target)) {
            chosen.add(options.get(index));
        }
        List<Long> uncovered = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            if ((target & (1 << i)) == 0) {
                uncovered.add(slots.get(i));
            }
        }
        return Result.of(chosen, uncovered);
    }

    private static int maskOf(Option option, Map<Long, Integer> bitOf) {
        int mask = 0;
        for (Long slotId : option.coveredSlotIds()) {
            Integer bit = bitOf.get(slotId);
            if (bit != null) {
                mask |= 1 << bit;
            }
        }
        return mask;
    }

    /** dp[덮은 칸] = (상품 수, 겹친 칸 수, 비용 합, 후보 번호 합) 최소. 직전 상태와 마지막 후보를 남겨 경로를 되짚는다 */
    private static final class Table {

        private final int start;
        private final int[] count;
        private final int[] overlap;
        private final long[] cost;
        private final long[] order;
        private final int[] previous;
        private final int[] via;

        private Table(int start, int size) {
            this.start = start;
            this.count = new int[size];
            this.overlap = new int[size];
            this.cost = new long[size];
            this.order = new long[size];
            this.previous = new int[size];
            this.via = new int[size];
            Arrays.fill(count, UNREACHED);
            count[start] = 0;
        }

        static Table fill(int start, int target, int[] masks, List<Option> options) {
            Table table = new Table(start, target + 1);
            long[] costs = options.stream().mapToLong(Option::cost).toArray();
            // 상품을 더하면 비트가 늘기만 하므로 (m | s > m) 작은 상태부터 보면 된다
            for (int mask = start; mask <= target; mask++) {
                if (table.count[mask] == UNREACHED) {
                    continue;
                }
                for (int i = 0; i < masks.length; i++) {
                    int next = mask | masks[i];
                    if (next != mask) {
                        table.relax(mask, next, i, Integer.bitCount(mask & masks[i]), costs[i]);
                    }
                }
            }
            return table;
        }

        private void relax(int from, int to, int option, int optionOverlap, long optionCost) {
            int newCount = count[from] + 1;
            int newOverlap = overlap[from] + optionOverlap;
            long newCost = cost[from] + optionCost;
            long newOrder = order[from] + option;
            boolean better = newCount != count[to] ? newCount < count[to]
                    : newOverlap != overlap[to] ? newOverlap < overlap[to]
                    : newCost != cost[to] ? newCost < cost[to]
                    : newOrder < order[to];
            if (better) {
                count[to] = newCount;
                overlap[to] = newOverlap;
                cost[to] = newCost;
                order[to] = newOrder;
                previous[to] = from;
                via[to] = option;
            }
        }

        /** start 에서 mask 까지 고른 후보 번호 (오름차순) */
        List<Integer> pathTo(int mask) {
            List<Integer> path = new ArrayList<>();
            for (int m = mask; m != start; m = previous[m]) {
                path.add(via[m]);
            }
            path.sort(null);
            return path;
        }
    }
}
