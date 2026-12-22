package com.sonchae.aicart.controller;

import org.springdoc.core.annotations.ParameterObject;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.aicart.service.AiCartDraftHistoryService;
import com.sonchae.aicart.controller.dto.response.DraftHistoryResponse;
import com.sonchae.aicart.controller.dto.request.DraftHistoryRequest;
import com.sonchae.aicart.controller.dto.request.ChatMessageRequest;
import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.aicart.controller.dto.request.DraftCreateRequest;
import com.sonchae.aicart.controller.dto.request.DraftUpdateRequest;
import com.sonchae.aicart.controller.dto.response.ChatReplyResponse;
import com.sonchae.aicart.controller.dto.response.DraftCreateResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.controller.specification.AiCartDraftSpecification;
import com.sonchae.aicart.service.AiCartChatService;
import com.sonchae.aicart.service.AiCartDraftCommitService;
import com.sonchae.aicart.service.AiCartDraftCopyService;
import com.sonchae.aicart.service.AiCartDraftService;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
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
    private final AiCartChatService chatService;
    private final AiCartDraftHistoryService historyService;
    private final AiCartDraftCopyService copyService;

    @PostMapping
    public ResponseEntity<DraftCreateResponse> createDraft(@LoginUser Long userId, @Valid @RequestBody DraftCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(draftService.createDraft(userId, request));
    }

    @GetMapping
    public ResponseEntity<CursorResponse<DraftHistoryResponse>> getDraftHistory(
            @LoginUser Long userId, @ParameterObject @Valid @ModelAttribute DraftHistoryRequest request) {
        return ResponseEntity.ok(historyService.getHistory(userId, request));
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

    @DeleteMapping("/{draftId}")
    public ResponseEntity<Void> deleteDraft(@LoginUser Long userId, @PathVariable Long draftId) {
        historyService.delete(userId, draftId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{draftId}/messages")
    public ResponseEntity<ChatReplyResponse> sendMessage(@LoginUser Long userId, @PathVariable Long draftId,
                                                         @Valid @RequestBody ChatMessageRequest request) {
        return ResponseEntity.ok(chatService.reply(userId, draftId, request));
    }

    @PostMapping("/{draftId}/copy")
    public ResponseEntity<DraftResponse> copyDraft(@LoginUser Long userId, @PathVariable Long draftId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(copyService.copy(userId, draftId));
    }

    @PostMapping("/{draftId}/commit")
    public ResponseEntity<CartResponse> commitDraft(@LoginUser Long userId, @PathVariable Long draftId,
                                                    @Valid @RequestBody DraftCommitRequest request) {
        return ResponseEntity.ok(commitService.commit(userId, draftId, request));
    }
}
