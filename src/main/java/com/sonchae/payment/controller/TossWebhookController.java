package com.sonchae.payment.controller;

import com.sonchae.payment.service.TossWebhookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 토스 웹훅 수신. <b>인증이 없다</b> — 토스가 부르므로 우리 토큰을 가질 수 없다.
 * 그래서 본문을 믿지 않고 토스에 직접 조회해 확인한다 ({@code ChargeService.applyFromWebhook}).
 *
 * <p><b>항상 200 이다.</b> 200 이 아니면 토스가 7회 재전송한다
 * (1·4·16·64·256·1024·4096분 간격, 3일 19시간 뒤 실패 처리).
 * 처리 실패는 {@code pg_webhook_log.process_result} 에 적고 대사 배치가 줍는다.
 *
 * <p>원문을 {@code String} 으로 받는다 — {@code raw_body} 에 그대로 적어야 하고,
 * 서명 검증({@code tosspayments-webhook-signature})도 원문에 대해 계산한다.
 * DTO 로 바로 받으면 Jackson 이 정규화한 뒤라 원문이 사라진다.
 *
 * <p>Swagger 에 노출하지 않는다 — 우리 API 가 아니라 토스가 부르는 콜백이다.
 */
@RestController
@RequestMapping("/api/webhooks/toss")
@RequiredArgsConstructor
public class TossWebhookController {

    private final TossWebhookService tossWebhookService;

    @PostMapping
    public ResponseEntity<Void> receive(@RequestBody String rawBody) {
        tossWebhookService.receive(rawBody);
        return ResponseEntity.ok().build();
    }
}
