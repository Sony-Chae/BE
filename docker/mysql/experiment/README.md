# 실험용 SQL

**마이그레이션이 아니다.** Flyway 가 자동으로 적용하면 안 되는 일시적 변경 스크립트를 둔다.
적용·원복 모두 손으로 하고, `flyway_schema_history` 에는 남지 않는다.

| 파일 | 용도 |
|---|---|
| `20261202_hotrow_fk_toggle.sql` | 핫 로우(`users`·`product`) 참조 FK 8개를 일시 추가한다. FK 유무에 따른 처리량 차이를 측정하는 04단계 실험용. 왕복 검증 완료 (FK 8 → 16 → 8) |
| `20261202_hotrow_fk_revert.sql` | 위 FK 8개를 제거해 기본 스키마로 되돌린다. FK 가 만든 인덱스는 남는다 (파일 주석 참고) |
| `20261215_best_seller_demo.sql` | 홈 판매 순위(`GET /api/products/best-sellers`) 시연용 주문 12건을 넣는다. 최근 3일만 집계하므로 **발표 당일에 다시 실행**한다. 여러 번 실행해도 쌓이지 않는다 |
| `20261215_best_seller_demo_revert.sql` | 위 시연용 주문만 지운다 |

```
적용   docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/experiment/<파일>
원복   위 명령으로 *_revert.sql 실행
       (또는 docker compose down -v && docker compose up -d 후 앱 실행 → Flyway 가 V1 부터 새로 만든다. 데이터 삭제됨)
```

`docker compose down` 만으로는 원복되지 않는다. 볼륨이 남아 있어 스키마가 그대로다.
