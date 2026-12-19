package com.sonchae.aicart.service;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 초안 처음 계산을 요청 스레드 밖에서 돌린다. 이미 판정해 둔 메뉴는 금방 끝나 요청이 기다렸다가 바로 돌려주고,
 * 처음 보는 메뉴는 재료 뽑기·판정 (LLM) 이 길어 "준비 중" 을 먼저 돌려준 뒤 끝나면 알린다.
 * LLM 응답을 기다리는 일이라 가상 스레드를 쓴다.
 */
@Component
public class AiCartDraftExecutor {

    /** 꺼질 때 돌고 있는 준비를 기다리는 최대 시간 */
    static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(20);

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Duration readyWait;

    /** @param readyWait 요청이 계산 끝을 기다리는 최대 시간. 넘으면 준비 중으로 응답한다 */
    public AiCartDraftExecutor(@Value("${ai-cart.draft.ready-wait:3s}") Duration readyWait) {
        this.readyWait = readyWait;
    }

    public <T> CompletableFuture<T> supply(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, executor);
    }

    public Duration readyWait() {
        return readyWait;
    }

    /**
     * 꺼질 때 새 작업은 안 받고, 돌고 있는 준비는 {@link #SHUTDOWN_WAIT} 까지 끝나길 기다린다 (배포 중 재시작에서 대부분 끝낸다).
     * 그래도 못 끝냈거나 갑자기 죽은 경우는 {@link AiCartDraftRecoveryScheduler} 가 실패로 정리한다.
     */
    @PreDestroy
    void shutdown() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(SHUTDOWN_WAIT.toMillis(), TimeUnit.MILLISECONDS)) {
            executor.shutdownNow();
        }
    }
}
