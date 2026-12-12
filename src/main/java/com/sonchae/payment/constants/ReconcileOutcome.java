package com.sonchae.payment.constants;

/**
 * 대사 한 건의 결과. <b>웹훅과 배치가 같은 복구 로직을 쓰고 트리거만 다르다</b> —
 * 조회로 토스 쪽 상태를 확인하고 우리를 그쪽에 맞추는 것이 양쪽 다 같다.
 *
 * <pre>
 * APPLIED    토스가 DONE 이었다 → 반영했다. 복구가 일어난 경우다
 * ALREADY    이미 반영돼 있었다
 * FAILED     토스가 거절·중단했다 → 실패로 확정했다 (점유가 있으면 해제)
 * EXPIRED    토스가 그 거래를 모르거나 만료됐다 → 만료로 확정했다 (점유 해제)
 * PENDING    아직 승인 전이다 (IN_PROGRESS). 다음 주기에 다시 본다
 * MISMATCH   조회 결과가 우리 거래와 맞지 않는다. <b>위조거나 데이터가 깨졌다</b>
 * ERROR      처리 중 실패. 다음 주기에 다시 본다
 * </pre>
 */
public enum ReconcileOutcome {
    APPLIED,
    ALREADY,
    FAILED,
    EXPIRED,
    PENDING,
    MISMATCH,
    ERROR
}
