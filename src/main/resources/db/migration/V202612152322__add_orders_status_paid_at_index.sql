-- 최근 3일 판매 순위 집계용. 결제 완료(PAID) 주문을 결제 시각 범위로 찾는다 (ProductMapper.findBestSellers).
ALTER TABLE orders
    ADD KEY idx_orders_status_paid_at (status, paid_at);
