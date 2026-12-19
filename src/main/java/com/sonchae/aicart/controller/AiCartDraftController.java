package com.sonchae.aicart.controller;

import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.aicart.controller.dto.request.DraftCreateRequest;
import com.sonchae.aicart.controller.dto.request.DraftUpdateRequest;
import com.sonchae.aicart.controller.dto.response.DraftCreateResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.controller.specification.AiCartDraftSpecification;
import com.sonchae.aicart.service.AiCartDraftCommitService;
import com.sonchae.aicart.service.AiCartDraftService;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai-cart/drafts")
@RequiredArgsConstructor
public class AiCartDraftController implements AiCartDraftSpecification {

    private final AiCartDraftService draftService;
    private final AiCartDraftCommitService commitService;

    @PostMapping
    public ResponseEntity<DraftCreateResponse> createDraft(@LoginUser Long userId, @Valid @RequestBody DraftCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(draftService.createDraft(userId, request));
    }

    @GetMapping("/{draftId}")
    public ResponseEntity<DraftResponse> getDraft(@LoginUser Long userId, @PathVariable Long draftId) {
        return ResponseEntity.ok(draftService.getDraft(userId, draftId));
    }

    @PatchMapping("/{draftId}")
    public ResponseEntity<DraftResponse> updateDraft(@LoginUser Long userId, @PathVariable Long draftId,
                                                     @Valid @RequestBody DraftUpdateRequest request) {
        return ResponseEntity.ok(draftService.updateDraft(userId, draftId, request));
    }

    @PostMapping("/{draftId}/commit")
    public ResponseEntity<CartResponse> commitDraft(@LoginUser Long userId, @PathVariable Long draftId,
                                                    @Valid @RequestBody DraftCommitRequest request) {
        return ResponseEntity.ok(commitService.commit(userId, draftId, request));
    }
}
