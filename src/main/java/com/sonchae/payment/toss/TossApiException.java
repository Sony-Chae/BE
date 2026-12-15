package com.sonchae.payment.toss;

/**
 * 토스가 200 이 아닌 응답을 주거나 통신 자체가 실패했다.
 *
 * <p>{@link TossClient} 는 <b>정책을 판단하지 않는다</b> — 토스가 뭐라고 했는지만 올려준다.
 * 이걸 {@code FAILED} 로 적을지 {@code CONFIRMING} 으로 남길지, 사용자에게 400 을 줄지
 * 503 을 줄지는 부르는 쪽이 정한다.
 *
 * @param error      토스가 준 {@code { code, message }}. 통신 실패면 code 가 null
 * @param httpStatus 응답 상태. <b>통신 실패·타임아웃이면 null</b>
 */
public class TossApiException extends RuntimeException {

    private final transient TossError error;
    private final Integer httpStatus;

    public TossApiException(TossError error, Integer httpStatus) {
        super("토스 응답 오류 status=" + httpStatus + " code=" + (error == null ? null : error.code()));
        this.error = error;
        this.httpStatus = httpStatus;
    }

    public TossError error() {
        return error;
    }

    public Integer httpStatus() {
        return httpStatus;
    }

    public String code() {
        return error == null ? null : error.code();
    }

    /**
     * <b>돈이 움직였는지 알 수 없다.</b> 이 값이 우리 상태를 가른다.
     *
     * <pre>
     * true   통신 실패·타임아웃·5xx  →  FAILED 로 적지 않는다. 대사가 조회해서 확정한다
     *                                 적어버리면 토스가 승인한 돈이 영구히 사라진다
     * false  4xx                    →  토스가 확정해서 거절했다. FAILED 로 적는다
     * </pre>
     */
    public boolean resultUnknown() {
        return httpStatus == null || httpStatus >= 500;
    }
}
