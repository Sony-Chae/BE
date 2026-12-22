package com.sonchae.aicart.service;

import com.sonchae.aicart.controller.dto.request.DraftHistoryRequest;
import com.sonchae.aicart.controller.dto.response.DraftHistoryResponse;
import com.sonchae.aicart.mapper.AiCartDraftMapper;
import com.sonchae.aicart.mapper.dto.DraftHistoryAmountRow;
import com.sonchae.aicart.mapper.dto.DraftHistoryCursor;
import com.sonchae.aicart.mapper.dto.DraftHistoryMenuRow;
import com.sonchae.aicart.mapper.dto.DraftHistoryRow;
import com.sonchae.aicart.mapper.dto.DraftPaidOrderRow;
import com.sonchae.global.common.CursorResponse;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 장보기 내역: 내 초안을 최신순으로 (준비 중·작성 중·담음. 준비 실패·버린 초안은 뺀다).
 * 메뉴와 금액은 페이지의 초안 id 로 한 번씩 읽어 붙인다 (쿼리 3개, 페이지 크기와 무관).
 */
@Service
@RequiredArgsConstructor
public class AiCartDraftHistoryService {

    private final AiCartDraftMapper mapper;

    /**
     * 내역에서 지운다 (버림으로 바꾼다 — 내역·조회에서 사라진다). 이미 장바구니에 담은 상품은 그대로 둔다.
     * 없거나 남의 초안, 준비 중인 초안은 404
     */
    @Transactional
    public void delete(Long userId, Long draftId) {
        if (mapper.markAbandoned(draftId, userId) == 0) {
            throw new com.sonchae.global.payload.exception.GeneralException(
                    com.sonchae.global.payload.code.error.AiCartErrorCode._DRAFT_NOT_FOUND);
        }
    }

    @Transactional(readOnly = true)
    public CursorResponse<DraftHistoryResponse> getHistory(Long userId, DraftHistoryRequest request) {
        Long cursorId = request.cursor() == null ? null : DraftHistoryCursor.decode(request.cursor()).id();
        List<DraftHistoryRow> rows = mapper.findHistory(userId, cursorId, request.size() + 1); // hasNext 판정용 한 건 더
        boolean hasNext = rows.size() > request.size();
        List<DraftHistoryRow> page = hasNext ? rows.subList(0, request.size()) : rows;
        if (page.isEmpty()) {
            return CursorResponse.of(List.of(), null);
        }
        List<Long> draftIds = page.stream().map(DraftHistoryRow::draftId).toList();
        Map<Long, List<String>> menus = mapper.findHistoryMenus(draftIds).stream().collect(Collectors.groupingBy(
                DraftHistoryMenuRow::draftId, Collectors.mapping(DraftHistoryMenuRow::menuName, Collectors.toList())));
        Map<Long, DraftHistoryAmountRow> amounts = mapper.findHistoryAmounts(draftIds).stream()
                .collect(Collectors.toMap(DraftHistoryAmountRow::draftId, Function.identity()));
        Map<Long, Long> paidOrders = mapper.findPaidOrderIds(draftIds).stream()
                .collect(Collectors.toMap(DraftPaidOrderRow::draftId, DraftPaidOrderRow::orderId));
        List<DraftHistoryResponse> content = page.stream()
                .map(row -> DraftHistoryResponse.of(row, menus.getOrDefault(row.draftId(), List.of()), amounts.get(row.draftId()),
                        paidOrders.get(row.draftId())))
                .toList();
        return CursorResponse.of(content, hasNext ? DraftHistoryCursor.from(page.getLast()).encode() : null);
    }
}
