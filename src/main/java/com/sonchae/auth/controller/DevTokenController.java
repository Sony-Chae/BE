package com.sonchae.auth.controller;

import com.sonchae.auth.controller.dto.response.DevTokenResponse;
import com.sonchae.auth.service.DevTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** loadtest 프로필에서만 빈이 생성된다. 다른 프로필에서는 /dev/** 가 404. */
@Profile("loadtest")
@Tag(name = "부하 테스트 (loadtest 프로필 전용)")
@RestController
@RequestMapping("/dev")
@RequiredArgsConstructor
public class DevTokenController {

    private final DevTokenService devTokenService;

    @Operation(summary = "테스트 토큰 일괄 발급",
            description = "더미 회원(provider=DUMMY)을 count 명까지 만들고 각 회원의 액세스 토큰을 반환합니다. "
                    + "다시 호출하면 기존 더미 회원을 재사용합니다. k6 의 setup() 에서 한 번 호출해 VU 별로 나눠 씁니다.")
    @PostMapping("/tokens")
    public ResponseEntity<List<DevTokenResponse>> issueTokens(
            @Parameter(description = "발급할 회원 수", example = "1000")
            @RequestParam(defaultValue = "1000") @Min(1) @Max(50_000) int count) {
        return ResponseEntity.ok(devTokenService.issue(count));
    }
}
