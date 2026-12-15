package com.sonchae.notification.controller.specification;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.notification.controller.dto.request.NotificationListRequest;
import com.sonchae.notification.controller.dto.response.NotificationResponse;
import com.sonchae.notification.controller.dto.response.UnreadCountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "알림", description = "내 알림 목록·읽음 처리·실시간 전달 API (인증 필요)")
public interface NotificationSpecification {

    @Operation(summary = "내 알림 목록 (무한스크롤)", description = """
            받은 알림을 최신순으로 돌려줍니다.

            - type=RESTOCK 이면 targetId 가 상품 id 입니다. 누르면 상품 상세로 보냅니다
            - 다음 페이지는 응답의 nextCursor 를 cursor 로 넘깁니다""")
    @ApiResponse(responseCode = "200", description = "성공 (없으면 content 가 빈 배열)")
    @ApiResponse(responseCode = "400", description = "size 범위 오류, cursor 형식 오류 (NOTIFICATION400-INVALID_CURSOR)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CursorResponse<NotificationResponse>> getNotifications(@Parameter(hidden = true) Long userId,
                                                                          NotificationListRequest request);

    @Operation(summary = "안 읽은 알림 수", description = "헤더의 종 아이콘 배지에 씁니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<UnreadCountResponse> getUnreadCount(@Parameter(hidden = true) Long userId);

    @Operation(summary = "알림 읽음 처리", description = "이미 읽은 알림이어도 성공입니다.")
    @ApiResponse(responseCode = "204", description = "성공")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 내 알림이 아님 (NOTIFICATION404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> readNotification(@Parameter(hidden = true) Long userId,
                                          @Parameter(description = "알림 id", example = "1") Long notificationId);

    @Operation(summary = "알림 모두 읽음 처리")
    @ApiResponse(responseCode = "204", description = "성공")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> readAllNotifications(@Parameter(hidden = true) Long userId);

    @Operation(summary = "실시간 알림 연결 (SSE)", description = """
            로그인한 동안 연결해 두면 새 알림을 바로 받습니다. Swagger 에서는 응답이 끝나지 않으니 프론트나 curl -N 으로 확인하세요.

            - 이벤트: `connected`(연결 직후 한 번), `notification`(새 알림. data 는 알림 목록의 항목과 같은 JSON)
            - 20초마다 `:heartbeat` 주석이 옵니다. 무시하면 됩니다
            - 다른 API 처럼 Authorization 헤더가 필요합니다. 브라우저 기본 EventSource 는 헤더를 못 보내므로 fetch 방식으로 연결하세요
            - 10분마다 서버가 연결을 끊습니다. 끊기면 다시 연결하고, 401 이면 토큰을 재발급받은 뒤 연결하세요
            - 끊긴 동안 온 알림은 다시 보내지 않습니다. 연결될 때마다 목록과 안 읽은 수를 다시 조회하세요""")
    @ApiResponse(responseCode = "200", description = "연결됨 (text/event-stream)",
            content = @Content(mediaType = "text/event-stream", schema = @Schema(implementation = NotificationResponse.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<SseEmitter> streamNotifications(@Parameter(hidden = true) Long userId);
}
