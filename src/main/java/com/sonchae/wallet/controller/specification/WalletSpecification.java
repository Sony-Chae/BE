package com.sonchae.wallet.controller.specification;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.wallet.controller.dto.request.LedgerListRequest;
import com.sonchae.wallet.controller.dto.response.LedgerResponse;
import com.sonchae.wallet.controller.dto.response.WalletResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "지갑", description = "잔액·변동 내역 조회 API (인증 필요)")
public interface WalletSpecification {

    @Operation(summary = "내 잔액 조회",
            description = "현재 잔액을 반환합니다.\n\n"
                    + "- 아직 거래가 없는 회원도 **잔액 0 으로 응답**합니다 (조회가 지갑을 만들지 않습니다). "
                    + "그 경우 `updatedAt` 은 null 입니다\n"
                    + "- `balance` 는 변동 내역 합계의 스냅샷입니다. 매번 합산하지 않기 위해 따로 저장합니다")
    @ApiResponse(responseCode = "200", description = "성공")
    ResponseEntity<WalletResponse> getWallet(@Parameter(hidden = true) Long userId);

    @Operation(summary = "잔액 변동 내역 조회 (무한스크롤)",
            description = "잔액이 **실제로 변한 기록**만 최신순으로 반환합니다.\n\n"
                    + "- 결제 시도·실패는 들어오지 않습니다 (주문 결제 기록 쪽에 남습니다)\n"
                    + "- `amount` 는 증가 양수·감소 음수이고, `balanceAfter` 는 그 기록 직후 잔액입니다\n"
                    + "- 첫 페이지는 `cursor` 를 비우고, 이후에는 직전 응답의 `nextCursor` 를 그대로 넘깁니다")
    @ApiResponse(responseCode = "200", description = "성공 (내역이 없으면 content = [], nextCursor = null)")
    @ApiResponse(responseCode = "400", description = "cursor 형식 오류 (WALLET400-INVALID_CURSOR) 또는 size 범위 오류",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CursorResponse<LedgerResponse>> getLedger(@Parameter(hidden = true) Long userId,
                                                             LedgerListRequest request);
}
