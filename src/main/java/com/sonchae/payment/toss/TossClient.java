package com.sonchae.payment.toss;

import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.ObjectMapper;

/**
 * 토스페이먼츠 HTTP 호출. <b>반드시 트랜잭션 밖에서 부른다</b> —
 * 트랜잭션 안에서 부르면 외부 지연만큼 DB 커넥션을 쥔다 (풀이 10개다).
 *
 * <p>호출 결과를 그대로 돌려주고 우리 DB 는 건드리지 않는다. 반영은 부르는 쪽이 한다.
 * 충전인지 주문 결제인지도 모른다 — 두 용도가 같은 API 를 쓰므로 이 클래스를 공유한다.
 *
 * <p><b>조회는 paymentKey 로만 한다.</b> orderId 조회
 * ({@code GET /v1/payments/orders/{orderId}}) 도 개별 연동 키로는 호출되지만 쓰지 않는다 —
 * 승인 흐름이 paymentKey 를 먼저 저장하므로 복구에 필요한 열쇠가 이미 있다.
 * 주문서형 키({@code gsk})를 쓰던 때는 이 엔드포인트가 {@code 404 NOT_FOUND_MERCHANT} 로 막혀 있었고,
 * 그 차이는 {@code TossClientConnectionTest} 가 지킨다.
 */
@Slf4j
@Component
@EnableConfigurationProperties(TossProperties.class)
public class TossClient {

    private static final String BASE_URI = "https://api.tosspayments.com";

    /**
     * 404 중에서 <b>"그런 거래가 없다"</b> 를 뜻하는 코드.
     * 같은 404 라도 {@code NOT_FOUND_MERCHANT} 는 우리 설정 오류이므로 여기 넣지 않는다 —
     * 섞으면 키·엔드포인트 문제가 "거래 없음" 으로 조용히 넘어간다.
     */
    private static final Set<String> ABSENT_CODES =
            Set.of("NOT_FOUND_PAYMENT", "NOT_FOUND_PAYMENT_SESSION");

    private final TossProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient = RestClient.builder()
            .requestFactory(timeoutFactory())
            .build();

    public TossClient(TossProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    private static JdkClientHttpRequestFactory timeoutFactory() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        // 승인은 카드사까지 다녀오므로 조회보다 길게 잡아야 한다. 트랜잭션 밖이라 커넥션을 쥐지 않는다
        factory.setReadTimeout(Duration.ofSeconds(15));
        return factory;
    }

    /**
     * {@code paymentKey} 로 조회한다. <b>복구의 수단이다</b> —
     * 승인 응답이 유실되면 우리 DB 가 "보냈는지" 를 모르는데, 조회로 토스 쪽 상태를 확인한다.
     * 상태를 바꾸지 않으므로 몇 번 호출해도 안전하고 멱등키도 필요 없다.
     *
     * <p>이 조회가 성립하려면 <b>confirm 호출 전에 paymentKey 를 저장</b>해야 한다.
     * 승인 후에 저장하면, 정작 복구가 필요한 거래들은 그 값이 비어 있다.
     *
     * @return 토스가 그 결제를 모르면 비어 있다
     */
    public Optional<TossPaymentResponse> findByPaymentKey(String paymentKey) {
        return get("/v1/payments/{paymentKey}", paymentKey);
    }

    /**
     * 결제 승인. <b>이 호출이 돈을 움직인다.</b>
     *
     * <p>{@code amount} 는 <b>우리 DB 에 저장된 금액</b>을 넘겨야 한다 —
     * successUrl 로 돌아온 값을 그대로 보내면 위조를 그대로 승인한다 (토스 문서 '자주 하는 실수').
     *
     * <p>{@code Idempotency-Key} 에 우리 주문번호를 쓴다. 같은 키로 재요청하면 토스가
     * <b>첫 응답을 그대로 돌려주므로</b> 중복 승인이 되지 않는다 (유효기간 15일).
     * 재시도할 때 같은 키를 다시 만들 수 있어야 해서 주문번호를 DB 에 저장해 둔다.
     *
     * @throws TossApiException 200 이 아닌 모든 경우. 토스가 준 code 와 상태를 그대로 담는다
     */
    public TossPaymentResponse confirm(String paymentKey, String orderId, int amount) {
        String payload = """
                {"paymentKey":"%s","orderId":"%s","amount":%d}""".formatted(paymentKey, orderId, amount);
        try {
            String body = restClient.post()
                    .uri(BASE_URI + "/v1/payments/confirm")
                    .header("Authorization", authorization())
                    .header("Idempotency-Key", orderId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .exchange((request, response) -> {
                        String text = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        if (response.getStatusCode().isError()) {
                            throw new TossApiException(parseError(text), response.getStatusCode().value());
                        }
                        return text;
                    });
            return parsePayment(body);
        } catch (RestClientException e) {
            // 연결 실패·타임아웃. 승인됐는지 알 수 없다 → httpStatus 를 null 로 둔다
            log.error("토스 승인 통신 실패 orderId={}", orderId, e);
            throw new TossApiException(null, null);
        }
    }

    /**
     * 결제 취소. <b>이 호출이 돈을 돌려준다.</b> 전액 취소만 쓴다 —
     * {@code cancelAmount} 를 보내지 않으면 전액이다 (부분 취소는 범위에서 접었다).
     *
     * <p>{@code Idempotency-Key} 를 쓴다. 문서가 이 엔드포인트에 "멱등키를 요청 헤더에 추가하면
     * 중복 취소 없이 안전하게 처리됩니다" 라고 명시한다. 승인과 같은 키를 쓸 수 없어
     * {@code {orderId}-cancel} 로 구분한다 — 같은 키면 승인 응답이 그대로 돌아온다.
     *
     * <p>응답은 승인과 같은 Payment 객체이고 {@code status} 가 {@code CANCELED} 다.
     * 취소 내역은 {@code cancels} 배열에 들어오지만 전액 취소라 읽지 않는다 — 원문은 보관한다.
     *
     * @throws TossApiException 200 이 아닌 모든 경우. 호출부가 code 로 영구 실패와 일시 실패를 가른다
     */
    public TossPaymentResponse cancel(String paymentKey, String orderId, String cancelReason) {
        String payload = """
                {"cancelReason":"%s"}""".formatted(cancelReason);
        try {
            String body = restClient.post()
                    .uri(BASE_URI + "/v1/payments/{paymentKey}/cancel", paymentKey)
                    .header("Authorization", authorization())
                    .header("Idempotency-Key", orderId + "-cancel")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .exchange((request, response) -> {
                        String text = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        if (response.getStatusCode().isError()) {
                            throw new TossApiException(parseError(text), response.getStatusCode().value());
                        }
                        return text;
                    });
            return parsePayment(body);
        } catch (RestClientException e) {
            // 연결 실패·타임아웃. 취소됐는지 알 수 없다 → httpStatus 를 null 로 둔다
            log.error("토스 취소 통신 실패 orderId={}", orderId, e);
            throw new TossApiException(null, null);
        }
    }

    private Optional<TossPaymentResponse> get(String path, String pathVariable) {
        try {
            String body = restClient.get()
                    .uri(BASE_URI + path, pathVariable)
                    .header("Authorization", authorization())
                    .exchange((request, response) -> readBody(response.getStatusCode(),
                            new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8)));
            return Optional.ofNullable(body).map(this::parsePayment);
        } catch (RestClientException e) {
            log.error("토스 통신 실패 path={} key={}", path, pathVariable, e);
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }
    }

    /** 응답 본문을 돌려주고, "거래 없음" 이면 null 을 돌려준다. 그 외 오류는 예외다. */
    private String readBody(HttpStatusCode status, String body) {
        if (status.value() == 404) {
            return meansAbsent(body) ? null : body;
        }
        if (status.isError()) {
            TossError error = parseError(body);
            log.error("토스 응답 오류 status={} code={} message={}",
                    status.value(), error.code(), error.message());
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }
        return body;
    }

    /**
     * 404 의 종류를 가른다. <b>토스는 "거래 없음" 과 "상점 거부" 를 모두 404 로 준다.</b>
     *
     * <pre>
     * NOT_FOUND_PAYMENT          존재하지 않는 결제 정보       → 정보다. 비어 있음으로 처리
     * NOT_FOUND_PAYMENT_SESSION  결제 진행 데이터 없음          → 같다
     * NOT_FOUND_MERCHANT         존재하지 않는 상점 정보        → 우리 설정 오류다. 예외
     * </pre>
     *
     * 404 를 전부 "없음" 으로 뭉개면 키·엔드포인트 문제가 정상 응답과 구분되지 않는다.
     *
     * @return "그런 거래가 없다" 를 뜻하면 true
     * @throws GeneralException 404 이지만 거래 없음이 아닐 때 (설정·권한 문제)
     */
    boolean meansAbsent(String body) {
        TossError error = parseError(body);
        if (ABSENT_CODES.contains(error.code())) {
            return true;
        }
        log.error("토스 404 인데 '거래 없음' 이 아니다 — 키·엔드포인트 설정을 확인해라 code={} message={}",
                error.code(), error.message());
        throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
    }

    /**
     * 키가 없으면 <b>기동이 아니라 호출이 실패한다</b>. 생성자에서 던지면 토스를 안 쓰는
     * 팀원도 앱을 못 띄운다 ({@code KakaoClient} 와 같은 방식).
     *
     * <p>Basic base64(SECRET_KEY<b>:</b>) — 콜론을 빼면 401 이다.
     * 토스 문서가 '자주 하는 실수' 1번으로 올려둔 항목이고, 빼고 돌려서 실제로 확인했다.
     */
    String authorization() {
        if (!StringUtils.hasText(properties.secretKey())) {
            log.error("TOSS_SECRET_KEY 가 비어 있다. .env 를 확인해라");
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }
        return "Basic " + Base64.getEncoder()
                .encodeToString((properties.secretKey() + ":").getBytes(StandardCharsets.UTF_8));
    }

    TossPaymentResponse parsePayment(String body) {
        try {
            return objectMapper.readValue(body, TossPaymentResponse.class).withRawBody(body);
        } catch (Exception e) {
            log.error("토스 응답 파싱 실패 body={}", body, e);
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }
    }

    private TossError parseError(String body) {
        try {
            return objectMapper.readValue(body, TossError.class);
        } catch (Exception e) {
            // 에러 본문조차 못 읽으면 코드를 알 수 없다. 원문은 로그로 남긴다
            log.error("토스 에러 본문 파싱 실패 body={}", body, e);
            return new TossError(null, body);
        }
    }
}
