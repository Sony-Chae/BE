-- 테스트 DB(sonchae_test)에만 들어가는 회원·상품. 내용을 바꾸면 다음 테스트 때 다시 적용된다.
INSERT IGNORE INTO users (provider, provider_id, nickname)
VALUES ('DUMMY', 'test-1', '테스트1'), ('DUMMY', 'test-2', '테스트2'), ('DUMMY', 'test-3', '테스트3');

-- 대분류(1~11)마다 5개. 1개로는 1만원이 안 되는 가격 (쿠폰 최소 금액 테스트)
INSERT IGNORE INTO product (report_no, name, category_id, product_gb, price)
SELECT CONCAT('test-', c.id, '-', n.no), CONCAT('테스트 상품 ', c.id, '-', n.no), c.id, '식품', 3000 + n.no * 500
FROM (SELECT MIN(id) AS id FROM category WHERE parent_id IS NOT NULL GROUP BY parent_id) c
         CROSS JOIN (SELECT 1 AS no UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) n
ORDER BY c.id, n.no;

INSERT INTO stock (product_id, quantity)
SELECT id, 100 FROM product WHERE report_no LIKE 'test-%'
ON DUPLICATE KEY UPDATE quantity = 100;
