package com.sonchae.notification.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.notification.controller.dto.request.NotificationSettingRequest;
import com.sonchae.notification.controller.dto.response.NotificationSettingResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "알림", description = "내 알림 목록·읽음 처리·실시간 전달 API (인증 필요)")
public interface NotificationSettingSpecification {

    @Operation(summary = "알림 설정 조회", description = "사용자 설정 화면의 알림 스위치에 씁니다. 바꾼 적 없으면 켜짐(true)입니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<NotificationSettingResponse> getNotificationSetting(@Parameter(hidden = true) Long userId);

    @Operation(summary = "알림 켜기·끄기", description = """
            - 끄면 새 알림이 오지 않습니다. 실시간으로도, 알림 목록에도 남지 않습니다
            - 꺼져 있는 동안 입고된 상품의 재입고 신청은 알림 없이 끝납니다. 다시 켜도 지난 알림은 오지 않습니다
            - 꺼져 있으면 재입고 알림을 새로 신청할 수 없습니다 (NOTIFICATION409-DISABLED)
            - 이미 받은 알림은 그대로 남아 있습니다""")
    @ApiResponse(responseCode = "200", description = "성공 (바뀐 설정)")
    @ApiResponse(responseCode = "400", description = "enabled 누락",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<NotificationSettingResponse> updateNotificationSetting(@Parameter(hidden = true) Long userId,
                                                                          NotificationSettingRequest request);
}
