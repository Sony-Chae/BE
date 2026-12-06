-- Existing issuance-only coupons retain NULL discount settings.
-- Amounts are in KRW. Percentage values are expressed from 0 to 100.
-- expires_at is the coupon campaign's expiration timestamp, stored in UTC.
ALTER TABLE coupon
    ADD COLUMN discount_type ENUM('FIXED', 'PERCENTAGE') NULL,
    ADD COLUMN discount_value DECIMAL(12, 2) NULL,
    ADD COLUMN min_order_amount BIGINT NULL,
    ADD COLUMN max_discount_amount BIGINT NULL,
    ADD COLUMN expires_at DATETIME(6) NULL,
    ADD CONSTRAINT chk_coupon_discount_value CHECK (
        (discount_type IS NULL AND discount_value IS NULL)
        OR (
            discount_type IS NOT NULL
            AND discount_value IS NOT NULL
            AND discount_value > 0
            AND (
                (discount_type = 'FIXED' AND discount_value = FLOOR(discount_value))
                OR (discount_type = 'PERCENTAGE' AND discount_value <= 100)
            )
        )
    ),
    ADD CONSTRAINT chk_coupon_min_order_amount CHECK (
        min_order_amount IS NULL OR min_order_amount >= 0
    ),
    ADD CONSTRAINT chk_coupon_max_discount_amount CHECK (
        max_discount_amount IS NULL
        OR (discount_type IS NOT NULL AND discount_type = 'PERCENTAGE' AND max_discount_amount > 0)
    );
