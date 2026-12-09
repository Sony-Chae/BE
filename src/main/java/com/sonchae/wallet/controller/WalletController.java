package com.sonchae.wallet.controller;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.security.LoginUser;
import com.sonchae.wallet.controller.dto.request.LedgerListRequest;
import com.sonchae.wallet.controller.dto.response.LedgerResponse;
import com.sonchae.wallet.controller.dto.response.WalletResponse;
import com.sonchae.wallet.controller.specification.WalletSpecification;
import com.sonchae.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 지갑은 회원당 하나라 /me 를 붙이지 않는다 (장바구니 /api/cart 와 같은 기준 —
 * 항상 내 것이므로 /me 가 정보를 더하지 않는다).
 */
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController implements WalletSpecification {

    private final WalletService walletService;

    @GetMapping
    public ResponseEntity<WalletResponse> getWallet(@LoginUser Long userId) {
        return ResponseEntity.ok(walletService.getWallet(userId));
    }

    @GetMapping("/ledger")
    public ResponseEntity<CursorResponse<LedgerResponse>> getLedger(
            @LoginUser Long userId,
            @ParameterObject @Valid @ModelAttribute LedgerListRequest request) {
        return ResponseEntity.ok(walletService.getLedger(userId, request));
    }
}
