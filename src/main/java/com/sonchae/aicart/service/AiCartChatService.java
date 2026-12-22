package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.controller.dto.request.ChatMessageRequest;
import com.sonchae.aicart.controller.dto.request.DraftChangeRequest;
import com.sonchae.aicart.constants.ChatActionType;
import com.sonchae.aicart.controller.dto.response.ChatActionResultResponse;
import com.sonchae.aicart.controller.dto.response.ChatPaymentResponse;
import com.sonchae.aicart.controller.dto.response.ChatReplyResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.domain.ChatAction;
import com.sonchae.aicart.domain.ChatPlan;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.service.OrderService;
import com.sonchae.wallet.mapper.WalletMapper;
import com.sonchae.wallet.mapper.dto.WalletRow;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 대화 한 마디: LLM 이 서버가 할 수 있는 동작을 고르고 (1번), {@link ChatPlan} 이 지금 장바구니와 맞춰 변경으로 바꾼다.
 * 고를 동작이 없으면 (질문·잡담·할 수 없는 요청) {@link ChatAnswerService} 가 장바구니를 조회하는 도구로 답 문장을 쓴다.
 * 바로 적용하면 화면 버튼과 같은 입구 ({@link AiCartDraftService#updateDraft}) 로 바꾸고, 물어봐야 하면 바꾸지 않고
 * 확인 후 적용할 변경을 돌려준다 (확인하면 화면이 PATCH). 대화 내용은 저장하지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AiCartChatService {

    private final ChatActionService actionService;
    private final ChatAnswerService answerService;
    private final AiCartDraftService draftService;
    private final WalletMapper walletMapper;

    /** LLM 호출이 있어 트랜잭션을 걸지 않는다 (바꾸기는 updateDraft 의 트랜잭션) */
    public ChatReplyResponse reply(Long userId, Long draftId, ChatMessageRequest request) {
        DraftView view = draftService.get(userId, draftId);
        if (!view.status().editable()) {
            throw new GeneralException(AiCartErrorCode._DRAFT_NOT_READY);
        }
        draftService.requireUnpaid(draftId); // LLM 을 부르기 전에
        List<ChatAction> actions = actionService.choose(view, request.message());
        ChatPlan plan = ChatPlan.of(view, actions, request.message(), actionService.resolveAllergies(actions));
        List<ChatActionResultResponse> results = plan.results().stream().map(ChatActionResultResponse::from).toList();
        if (answerOnly(actions)) {
            // 질문·잡담·할 수 없는 요청: 바꿀 것이 없다. LLM 이 장바구니를 조회해 답한다 (실패하면 answer 없이 → 화면 안내 문장)
            String answer = answerService.answer(draftService.getDraft(userId, draftId), request.message()).orElse(null);
            return answer == null ? ChatReplyResponse.of(results, null, List.of(), 0, null) : ChatReplyResponse.answered(results, answer);
        }
        boolean pay = results.stream().anyMatch(r -> r.type() == ChatActionType.PAY);
        if (plan.confirm()) {
            return ChatReplyResponse.of(results, null, plan.changes().stream().map(DraftChangeRequest::from).toList(), plan.pinnedCount(),
                    pay ? payment(userId, draftService.getDraft(userId, draftId)) : null);
        }
        DraftResponse draft = plan.changed() ? draftService.updateDraft(userId, draftId, request.version(), plan.changes()) : null;
        if (draft != null && !plan.addedIngredients().isEmpty()) {
            List<String> noProduct = uncovered(draftService.get(userId, draftId), plan.addedIngredients());
            results = plan.results().stream().flatMap(r -> r.splitNoProduct(noProduct).stream()).map(ChatActionResultResponse::from).toList();
        }
        return ChatReplyResponse.of(results, draft, List.of(), 0,
                pay ? payment(userId, draft != null ? draft : draftService.getDraft(userId, draftId)) : null);
    }

    /** 고른 동작이 없거나 할 수 없는 요청뿐이면 답하기로 넘긴다 */
    private static boolean answerOnly(List<ChatAction> actions) {
        return actions.stream().allMatch(a -> a.type() == ChatActionType.UNSUPPORTED);
    }

    /** 더한 재료 중 담을 상품이 없어 칸이 빈 것 (이름은 사용자가 말한 그대로) */
    private static List<String> uncovered(DraftView view, List<String> added) {
        return added.stream().filter(name -> view.menus().stream().anyMatch(m -> m.slots().stream()
                .filter(s -> ChatPlan.normalizeName(s.ingredient()).equals(ChatPlan.normalizeName(name)))
                .anyMatch(s -> m.items().stream().noneMatch(i -> i.slotIds().contains(s.slotId()))))).toList();
    }

    /** 결제 안내: 지갑 잔액과 이 초안을 담아 결제할 때 필요한 금액 (쿠폰 전. 실제 금액은 주문서) */
    private ChatPaymentResponse payment(Long userId, DraftResponse draft) {
        int balance = walletMapper.findByUserId(userId).map(WalletRow::balance).orElse(0);
        int itemsAmount = draft.menus().stream().flatMap(m -> m.items().stream()).mapToInt(i -> i.salePrice() * i.quantity()).sum();
        return ChatPaymentResponse.of(balance, itemsAmount, OrderService.SHIPPING_FEE);
    }
}
