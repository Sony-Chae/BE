package com.sonchae.stock.service;

import com.sonchae.notification.service.RestockNotificationService;
import com.sonchae.stock.controller.dto.response.RestockResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 입고. 재고 증가와 재입고 알림 저장이 한 트랜잭션이고, 실시간 전달은 커밋된 뒤에 한다. */
@Service
@RequiredArgsConstructor
public class RestockService {

    private final StockService stockService;
    private final RestockNotificationService restockNotificationService;

    @Transactional
    public RestockResponse restock(Long productId, int quantity) {
        int quantityAfter = stockService.restock(productId, quantity);
        boolean wasSoldOut = quantityAfter == quantity;
        int notifiedCount = wasSoldOut ? restockNotificationService.notifyRestocked(productId) : 0;
        return RestockResponse.of(productId, quantityAfter, notifiedCount);
    }
}
