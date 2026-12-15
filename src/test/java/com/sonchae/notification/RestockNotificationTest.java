package com.sonchae.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.sonchae.global.payload.code.BaseCode;
import com.sonchae.global.payload.code.error.NotificationErrorCode;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.global.security.jwt.JwtProvider;
import com.sonchae.notification.controller.dto.request.NotificationListRequest;
import com.sonchae.notification.controller.dto.response.NotificationResponse;
import com.sonchae.notification.service.NotificationService;
import com.sonchae.notification.service.NotificationSettingService;
import com.sonchae.notification.service.RestockNotificationService;
import com.sonchae.stock.service.RestockService;
import com.sonchae.user.constants.Role;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/** 신청 → 입고 → 저장 → SSE 전달을 실제 서버·DB 로 확인한다. 회원은 없는 id 를 써서 로컬 데이터와 섞이지 않는다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {"toss.reconcile.enabled=false", "management.server.port=0"})
@DisplayName("재입고 알림")
class RestockNotificationTest {

    private static final Long ALICE = 9_000_000_001L;
    private static final Long BOB = 9_000_000_002L;
    private static final Long CAROL = 9_000_000_003L;

    @Value("${local.server.port}") int port;
    @Autowired RestockNotificationService restockNotificationService;
    @Autowired NotificationService notificationService;
    @Autowired NotificationSettingService notificationSettingService;
    @Autowired RestockService restockService;
    @Autowired JwtProvider jwtProvider;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactionTemplate;

    private final HttpClient http = HttpClient.newHttpClient();
    private final List<Stream> streams = new ArrayList<>();
    private Long productId;
    private int originalQuantity;

    @BeforeEach
    void setUp() {
        productId = jdbc.queryForObject("SELECT product_id FROM stock WHERE quantity > 0 ORDER BY product_id DESC LIMIT 1", Long.class);
        originalQuantity = quantity();
        setQuantity(0);
        cleanUp();
    }

    @AfterEach
    void tearDown() {
        streams.forEach(Stream::close);
        setQuantity(originalQuantity);
        jdbc.update("DELETE FROM stock_history WHERE product_id = ? AND reason = 'ADMIN_ADJUST'", productId);
        cleanUp();
    }

    @Test
    @DisplayName("접속 중인 신청자는 탭마다 바로 받고, 접속하지 않은 신청자는 목록에서 본다. 신청은 한 번으로 끝난다")
    void 입고하면_알림() throws Exception {
        restockNotificationService.subscribe(ALICE, productId);
        restockNotificationService.subscribe(BOB, productId);
        Stream tab1 = connect(ALICE);
        Stream tab2 = connect(ALICE);
        Stream notSubscribed = connect(CAROL);

        HttpResponse<String> response = post("/api/admin/products/" + productId + "/restocks",
                jwtProvider.createAccessToken(CAROL, Role.ADMIN), "{\"quantity\": 50}");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.body()).contains("\"stockQuantity\":50", "\"notifiedCount\":2");
        for (Stream tab : List.of(tab1, tab2)) {
            await().atMost(Duration.ofSeconds(3)).until(() -> tab.count("event:notification") == 1);
            assertThat(String.join("\n", tab.lines)).contains("\"type\":\"RESTOCK\"", "\"targetId\":" + productId);
        }
        assertThat(notSubscribed.count("event:notification")).isZero();
        assertThat(notifications(BOB)).singleElement().satisfies(n -> {
            assertThat(n.targetId()).isEqualTo(productId);
            assertThat(n.read()).isFalse();
        });

        // 다시 품절됐다 들어와도 새로 신청하지 않았으면 받지 않는다
        setQuantity(0);
        assertThat(restockService.restock(productId, 10).notifiedCount()).isZero();
        assertThat(notifications(ALICE)).hasSize(1);
        assertThat(restockNotificationService.getSubscription(ALICE, productId).subscribed()).isFalse();
    }

    @Test
    @DisplayName("입고가 롤백되면 알림이 저장되지도 전송되지도 않고 신청도 남는다")
    void 롤백() throws Exception {
        restockNotificationService.subscribe(ALICE, productId);
        Stream stream = connect(ALICE);

        transactionTemplate.executeWithoutResult(status -> {
            assertThat(restockService.restock(productId, 10).notifiedCount()).isEqualTo(1);
            status.setRollbackOnly();
        });

        Thread.sleep(300);
        assertThat(stream.count("event:notification")).isZero();
        assertThat(notifications(ALICE)).isEmpty();
        assertThat(restockNotificationService.getSubscription(ALICE, productId).subscribed()).isTrue();
        assertThat(quantity()).isZero();
    }

    @Test
    @DisplayName("브라우저가 닫혀 있어도 입고는 성공하고 알림은 저장된다")
    void 끊긴_연결() throws Exception {
        restockNotificationService.subscribe(ALICE, productId);
        connect(ALICE).close();

        assertThat(restockService.restock(productId, 10).stockQuantity()).isEqualTo(10);
        assertThat(notifications(ALICE)).hasSize(1);
    }

    @Test
    @DisplayName("알림을 끄면 저장도 전송도 되지 않고 새로 신청할 수 없다. 다시 켜면 받을 수 있다")
    void 알림_끄기() throws Exception {
        assertThat(notificationSettingService.getSetting(ALICE).enabled()).isTrue(); // 기본은 켜짐
        restockNotificationService.subscribe(ALICE, productId);
        restockNotificationService.subscribe(BOB, productId);
        Stream stream = connect(ALICE);
        HttpResponse<String> off = http.send(request("/api/users/me/notification-settings",
                jwtProvider.createAccessToken(ALICE, Role.USER)).header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{\"enabled\": false}")).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(off.statusCode()).isEqualTo(200);
        assertThat(off.body()).isEqualTo("{\"enabled\":false}");

        assertThat(restockService.restock(productId, 10).notifiedCount()).isEqualTo(1); // BOB 만
        Thread.sleep(300);
        assertThat(stream.count("event:notification")).isZero();
        assertThat(notifications(ALICE)).isEmpty();
        assertThat(restockNotificationService.getSubscription(ALICE, productId).subscribed()).isFalse();

        setQuantity(0);
        assertFails(NotificationErrorCode._NOTIFICATION_DISABLED, () -> restockNotificationService.subscribe(ALICE, productId));
        notificationSettingService.update(ALICE, true);
        restockNotificationService.subscribe(ALICE, productId);
        restockService.restock(productId, 10);
        await().atMost(Duration.ofSeconds(3)).until(() -> stream.count("event:notification") == 1);
    }

    @Test
    @DisplayName("주문 취소로 재고가 조금 돌아온 뒤 입고해도 기다리던 신청자에게 알린다")
    void 취소로_재고가_돌아온_뒤_입고() {
        restockNotificationService.subscribe(ALICE, productId);
        setQuantity(1); // 주문 취소로 돌아온 재고

        var response = restockService.restock(productId, 50);

        assertThat(response.stockQuantity()).isEqualTo(51);
        assertThat(response.notifiedCount()).isEqualTo(1);
        assertThat(notifications(ALICE)).hasSize(1);
        assertThat(restockNotificationService.getSubscription(ALICE, productId).subscribed()).isFalse();
    }

    @Test
    @DisplayName("신청과 입고가 동시에 들어와도, 이미 입고된 상품을 계속 기다리는 신청은 남지 않는다")
    void 신청과_입고_경합() {
        for (int i = 0; i < 30; i++) {
            setQuantity(0);
            cleanUp();
            CompletableFuture<Void> subscribe = CompletableFuture.runAsync(() -> {
                try {
                    restockNotificationService.subscribe(ALICE, productId);
                } catch (GeneralException e) {
                    assertThat(e.getCode()).isEqualTo(StockErrorCode._STOCK_AVAILABLE); // 입고가 먼저 끝난 경우
                }
            });
            restockService.restock(productId, 10);
            subscribe.join();
            assertThat(restockNotificationService.getSubscription(ALICE, productId).subscribed()).isFalse();
        }
    }

    @Test
    @DisplayName("신청할 수 없는 경우와 취소")
    void 신청_거절과_취소() {
        restockNotificationService.subscribe(ALICE, productId);
        assertFails(StockErrorCode._RESTOCK_ALREADY_SUBSCRIBED, () -> restockNotificationService.subscribe(ALICE, productId));
        assertFails(ProductErrorCode._PRODUCT_NOT_FOUND, () -> restockNotificationService.subscribe(ALICE, -1L));
        assertFails(ProductErrorCode._PRODUCT_NOT_FOUND, () -> restockService.restock(-1L, 1));

        restockNotificationService.unsubscribe(ALICE, productId);
        restockNotificationService.unsubscribe(ALICE, productId); // 두 번 취소해도 성공
        assertThat(restockNotificationService.getSubscription(ALICE, productId).subscribed()).isFalse();
        assertThat(restockNotificationService.getSubscription(null, productId).subscribed()).isFalse();

        setQuantity(1);
        assertFails(StockErrorCode._STOCK_AVAILABLE, () -> restockNotificationService.subscribe(ALICE, productId));
    }

    @Test
    @DisplayName("목록은 최신순으로 이어 받고, 읽음 처리는 내 알림에만 된다")
    void 목록과_읽음() {
        for (int i = 0; i < 3; i++) {
            setQuantity(0);
            restockNotificationService.subscribe(ALICE, productId);
            restockService.restock(productId, 1);
        }
        var first = notificationService.getNotifications(ALICE, new NotificationListRequest(null, 2));
        var second = notificationService.getNotifications(ALICE, new NotificationListRequest(first.nextCursor(), 2));
        assertThat(first.content()).hasSize(2);
        assertThat(second.content()).hasSize(1);
        assertThat(second.hasNext()).isFalse();
        Long newest = first.content().getFirst().notificationId();
        assertThat(newest).isGreaterThan(second.content().getFirst().notificationId());

        assertFails(NotificationErrorCode._NOTIFICATION_NOT_FOUND, () -> notificationService.read(BOB, newest));
        notificationService.read(ALICE, newest);
        notificationService.read(ALICE, newest); // 이미 읽었어도 성공
        assertThat(notificationService.getUnreadCount(ALICE).unreadCount()).isEqualTo(2);
        notificationService.readAll(ALICE);
        assertThat(notificationService.getUnreadCount(ALICE).unreadCount()).isZero();
    }

    @Test
    @DisplayName("토큰이 없으면 401, 관리자가 아니면 입고할 수 없다")
    void 권한() throws Exception {
        HttpResponse<String> anonymous = http.send(request("/api/users/me/notifications/stream", null).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(anonymous.statusCode()).isEqualTo(401);
        assertThat(post("/api/products/" + productId + "/restock-subscriptions", null, "").statusCode()).isEqualTo(401);
        assertThat(post("/api/admin/products/" + productId + "/restocks",
                jwtProvider.createAccessToken(ALICE, Role.USER), "{\"quantity\": 1}").statusCode()).isEqualTo(403);
        assertThat(quantity()).isZero();
    }

    // ---------- 도우미 ----------

    private List<NotificationResponse> notifications(Long userId) {
        return notificationService.getNotifications(userId, new NotificationListRequest(null, null)).content();
    }

    private HttpRequest.Builder request(String path, String token) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        return token == null ? builder : builder.header("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> post(String path, String token, String body) throws Exception {
        return http.send(request(path, token).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private Stream connect(Long userId) throws Exception {
        HttpResponse<InputStream> response = http.send(
                request("/api/users/me/notifications/stream", jwtProvider.createAccessToken(userId, Role.USER)).GET().build(),
                HttpResponse.BodyHandlers.ofInputStream());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("text/event-stream");
        Stream stream = new Stream(response.body());
        streams.add(stream);
        await().atMost(Duration.ofSeconds(3)).until(() -> stream.count("event:connected") == 1);
        return stream;
    }

    private int quantity() {
        return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productId);
    }

    private void setQuantity(int quantity) {
        jdbc.update("UPDATE stock SET quantity = ? WHERE product_id = ?", quantity, productId);
    }

    private void cleanUp() {
        jdbc.update("DELETE FROM restock_subscription WHERE user_id IN (?, ?, ?)", ALICE, BOB, CAROL);
        jdbc.update("DELETE FROM notification_setting WHERE user_id IN (?, ?, ?)", ALICE, BOB, CAROL);
        jdbc.update("DELETE FROM notification WHERE user_id IN (?, ?, ?)", ALICE, BOB, CAROL);
    }

    private static void assertFails(BaseCode expected, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(expected);
    }

    /** 열린 SSE 응답을 줄 단위로 모은다 */
    private static class Stream {
        final List<String> lines = new CopyOnWriteArrayList<>();
        private final InputStream body;

        Stream(InputStream body) {
            this.body = body;
            Thread.startVirtualThread(() -> {
                Scanner scanner = new Scanner(body, StandardCharsets.UTF_8);
                while (scanner.hasNextLine()) lines.add(scanner.nextLine());
            });
        }

        long count(String line) {
            return lines.stream().filter(line::equals).count();
        }

        void close() {
            try {
                body.close();
            } catch (Exception ignored) { // 이미 닫힘
            }
        }
    }
}
