package com.sonchae.payment.service;

import com.sonchae.payment.constants.WebhookResult;
import com.sonchae.payment.controller.dto.request.TossWebhookRequest;
import com.sonchae.payment.domain.PgWebhookLog;
import com.sonchae.payment.mapper.PgWebhookLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * 토스 웹훅 수신. <b>무슨 일이 있어도 200 을 돌려준다</b> —
 * 200 이 아니면 토스가 1·4·16·64·256·1024·4096분 간격으로 7회 재전송한다 (3일 19시간).
 * 우리 버그 때문에 7번 더 받을 이유가 없다.
 *
 * <p><b>원문을 먼저 적고 처리는 그 다음이다.</b> 처리에 실패해도 무엇을 받았는지는 남아야
 * 사후 추적이 되고, 실패는 {@code process_result} 에 적어 대사 배치가 줍는다.
 *
 * <p>웹훅은 <b>신뢰할 수 없는 채널</b>이다 — 유실·중복·순서 뒤바뀜이 정상이고,
 * 인증이 없어 누구나 보낼 수 있다. 그래서 본문의 값으로 상태를 판단하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TossWebhookService {

    private static final String PAYMENT_STATUS_CHANGED = "PAYMENT_STATUS_CHANGED";

    private final PgWebhookLogMapper webhookLogMapper;
    private final ChargeService chargeService;
    private final ObjectMapper objectMapper;

    /**
     * 수신 → 기록 → 처리 → 결과 기록. <b>어느 단계에서 실패해도 예외를 밖으로 내지 않는다.</b>
     *
     * @param rawBody 원문. {@code raw_body} 에 그대로 적고, 나중에 서명 검증에도 쓴다
     */
    public void receive(String rawBody) {
        TossWebhookRequest request = parse(rawBody);
        PgWebhookLog webhookLog = PgWebhookLog.received(
                request == null ? null : request.eventType(),
                request == null ? null : request.orderId(),
                request == null ? null : request.paymentKey(),
                rawBody);
        try {
            webhookLogMapper.insert(webhookLog);
        } catch (RuntimeException e) {
            // 기록조차 못 했다. 로그가 마지막 수단이다
            log.error("웹훅 기록 실패 body={}", rawBody, e);
            return;
        }

        WebhookResult result;
        try {
            result = dispatch(request);
        } catch (RuntimeException e) {
            log.error("웹훅 처리 실패 id={} orderId={}", webhookLog.getId(), webhookLog.getPgOrderId(), e);
            result = WebhookResult.ERROR;
        }
        updateResultQuietly(webhookLog.getId(), result);
    }

    /**
     * 이벤트 종류와 용도로 갈라 보낸다.
     *
     * <p>지금은 충전만 처리한다 — 바로결제({@code purpose=ORDER_PAYMENT})는 미구현이라
     * 그 주문번호의 웹훅은 {@code UNMATCHED} 로 떨어진다. 그 단계에서 분기를 추가한다.
     */
    private WebhookResult dispatch(TossWebhookRequest request) {
        if (request == null || request.data() == null) {
            return WebhookResult.ERROR;
        }
        if (!PAYMENT_STATUS_CHANGED.equals(request.eventType())) {
            // 가상계좌 입금(DEPOSIT_CALLBACK)·취소 상태 변경 등은 아직 다루지 않는다
            log.info("처리하지 않는 웹훅 이벤트 eventType={}", request.eventType());
            return WebhookResult.SKIPPED;
        }
        return chargeService.applyFromWebhook(request);
    }

    private TossWebhookRequest parse(String rawBody) {
        try {
            return objectMapper.readValue(rawBody, TossWebhookRequest.class);
        } catch (Exception e) {
            // 파싱 실패해도 원문은 기록한다. 우리 매핑이 틀렸을 수도 있다
            log.error("웹훅 본문 파싱 실패 body={}", rawBody, e);
            return null;
        }
    }

    @Transactional(timeout = 3)
    public void updateResultQuietly(Long id, WebhookResult result) {
        try {
            webhookLogMapper.updateResult(id, result);
        } catch (RuntimeException e) {
            log.error("웹훅 결과 기록 실패 id={} result={}", id, result, e);
        }
    }
}
