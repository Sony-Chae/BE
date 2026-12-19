package com.sonchae.aicart.domain;

import java.util.Comparator;

/**
 * 후보 정렬 키. 판정 묶음 번호 → 맞는 정도(대표 → 맞음 → 애매) → 주원료 함량 높은 순 → (함량이 없으면 뒤로)
 * → 이름(공백 제외) 짧은 순 → 상품 id 순. 커서도 이 키를 그대로 담는다 — 마지막으로 보낸 후보의 키보다 뒤인 것만 다음 페이지로 준다.
 *
 * <p>묶음 번호가 맨 앞인 이유: 판정은 사용자끼리 공용으로 저장되는데, 추천 상품이 "지금까지 판정한 것 중 1등" 이면
 * 다른 사람의 요청(알레르기로 다음 묶음을 더 판정)이 내 추천 상품을 바꾼다 (측정 6-2-9). 앞 묶음을 항상 앞에 두면
 * 저장본이 늘어도 같은 요청에는 같은 답이 나온다. 저장본은 속도만 바꾸고 답은 바꾸지 않는다.
 *
 * @param batch   {@link CandidatesToJudge#batchIndex} 의 묶음 번호. LLM 판정이 없으면 모두 0
 * @param fitRank {@link com.sonchae.aicart.constants.FitGrade} 의 순서. LLM 판정이 없으면 모두 0
 * @param ratio   주원료 함량 %. 원재료에 없으면 null
 */
public record CandidateKey(int batch, int fitRank, Double ratio, int nameLength, long productId)
        implements Comparable<CandidateKey> {

    private static final Comparator<CandidateKey> ORDER = Comparator
            .comparingInt(CandidateKey::batch)
            .thenComparingInt(CandidateKey::fitRank)
            .thenComparing(CandidateKey::ratio, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparingInt(CandidateKey::nameLength)
            .thenComparingLong(CandidateKey::productId);

    @Override
    public int compareTo(CandidateKey other) {
        return ORDER.compare(this, other);
    }
}
