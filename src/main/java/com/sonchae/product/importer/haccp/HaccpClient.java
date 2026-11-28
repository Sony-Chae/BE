package com.sonchae.product.importer.haccp;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Component
public class HaccpClient {

    private static final String BASE_URL = "https://apis.data.go.kr/B553748/CertImgListServiceV3";

    // 공공데이터 게이트웨이가 가끔 30초 동안 붙잡고 있다가 504 를 주므로, 15초에서 끊고 재시도하는 편이 빠르다
    private final RestClient restClient = RestClient.builder()
            .baseUrl(BASE_URL)
            .requestFactory(timeoutFactory())
            .build();
    private final JsonMapper jsonMapper;
    private final String serviceKey;

    public HaccpClient(JsonMapper jsonMapper, @Value("${haccp.service-key:}") String serviceKey) {
        this.jsonMapper = jsonMapper;
        this.serviceKey = serviceKey;
    }

    private static JdkClientHttpRequestFactory timeoutFactory() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(15));
        return factory;
    }

    public HaccpResponse fetchPage(int pageNo, int numOfRows) {
        if (serviceKey.isBlank()) {
            throw new IllegalStateException("HACCP_SERVICE_KEY 가 설정되지 않았습니다 (.env 확인)");
        }
        // 응답 Content-Type 이 text/json 이라 기본 JSON 컨버터가 매칭되지 않음 → 문자열로 받아 직접 파싱
        String json = restClient.get()
                .uri(uri -> uri.path("/getCertImgListServiceV3")
                        .queryParam("ServiceKey", serviceKey)
                        .queryParam("returnType", "json")
                        .queryParam("pageNo", pageNo)
                        .queryParam("numOfRows", numOfRows)
                        .build())
                .retrieve()
                .body(String.class);

        HaccpResponse response = jsonMapper.readValue(json, HaccpResponse.class);
        if (response.header() == null || !"OK".equals(response.header().resultCode())) {
            throw new IllegalStateException("HACCP API 오류 (page " + pageNo + "): " + json);
        }
        return response;
    }
}
