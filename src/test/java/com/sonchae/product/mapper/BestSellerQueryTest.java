package com.sonchae.product.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.sonchae.product.mapper.dto.BestSellerRow;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

/** 실제 DB 로 집계 조건을 확인한다. 넣은 주문은 테스트가 끝나면 롤백된다. */
@SpringBootTest
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@Transactional
class BestSellerQueryTest {

    /** 로컬 DB 에 이미 있는 주문보다 항상 위에 오도록 크게 잡는다 */
    private static final int BIG = 1_000_000;

    @Autowired ProductMapper productMapper;
    @Autowired JdbcTemplate jdbc;

    @Test
    void 결제_완료_주문만_상품별로_합쳐_많이_팔린_순으로_나온다() {
        LocalDateTime now = LocalDateTime.now();
        List<Long> ids = jdbc.queryForList("SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id "
                + "WHERE s.quantity > 0 "
                + "AND NOT EXISTS (SELECT 1 FROM order_item oi WHERE oi.product_id = p.id) ORDER BY p.id LIMIT 6", Long.class);
        Long first = ids.get(0), second = ids.get(1), canceled = ids.get(2), pending = ids.get(3),
                old = ids.get(4), soldOut = ids.get(5);
        order(first, BIG, "PAID", now.minusHours(1));
        order(first, BIG, "PAID", now.minusDays(2));
        order(second, BIG + 1, "PAID", now.minusHours(1));
        order(canceled, BIG * 5, "CANCELED", now.minusHours(1));
        order(pending, BIG * 5, "PENDING", null);
        order(old, BIG * 5, "PAID", now.minusDays(3).minusMinutes(1));
        order(soldOut, BIG * 5, "PAID", now.minusHours(1));
        jdbc.update("UPDATE stock SET quantity = 0 WHERE product_id = ?", soldOut);

        List<BestSellerRow> rows = productMapper.findBestSellers(now.minusDays(3), 10);

        assertThat(rows).hasSizeLessThanOrEqualTo(10);
        assertThat(rows.subList(0, 2)).extracting(BestSellerRow::getId).containsExactly(first, second);
        assertThat(rows.getFirst().getSoldCount()).isEqualTo(2L * BIG);
        assertThat(rows.getFirst().getName()).isNotBlank();
        assertThat(rows.getFirst().getCategoryName()).isNotBlank();
        assertThat(rows.stream().filter(r -> r.getSoldCount() >= BIG)).hasSize(2);
        assertThat(productMapper.findBestSellers(now.minusDays(3), 1)).hasSize(1);
    }

    private void order(Long productId, int quantity, String status, LocalDateTime paidAt) {
        jdbc.update("INSERT INTO orders (user_id, status, items_amount, total_amount, expires_at, paid_at) "
                + "VALUES (0, ?, 0, 0, NOW(6), ?)", status, paidAt);
        Long orderId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("INSERT INTO order_item (order_id, product_id, product_name, original_price, unit_price, quantity) "
                + "VALUES (?, ?, 'test', 0, 0, ?)", orderId, productId, quantity);
    }
}
