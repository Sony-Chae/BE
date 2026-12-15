package com.sonchae.notification.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.notification.controller.dto.response.RestockSubscriptionResponse;
import com.sonchae.notification.controller.specification.RestockSubscriptionSpecification;
import com.sonchae.notification.service.RestockNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products/{productId}/restock-subscriptions")
@RequiredArgsConstructor
public class RestockSubscriptionController implements RestockSubscriptionSpecification {

    private final RestockNotificationService restockNotificationService;

    @GetMapping
    public ResponseEntity<RestockSubscriptionResponse> getRestockSubscription(@LoginUser Long userId,
                                                                              @PathVariable Long productId) {
        return ResponseEntity.ok(restockNotificationService.getSubscription(userId, productId));
    }

    @PostMapping
    public ResponseEntity<RestockSubscriptionResponse> subscribeRestock(@LoginUser Long userId,
                                                                        @PathVariable Long productId) {
        RestockSubscriptionResponse response = restockNotificationService.subscribe(userId, productId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping
    public ResponseEntity<Void> unsubscribeRestock(@LoginUser Long userId, @PathVariable Long productId) {
        restockNotificationService.unsubscribe(userId, productId);
        return ResponseEntity.noContent().build();
    }
}
