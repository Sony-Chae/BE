# 실험용 SQL

**마이그레이션이 아니다.** Flyway·init 이 자동으로 적용하면 안 되는 스크립트를 둔다.

손으로 적용하고, 측정이 끝나면 `docker compose down && docker compose up -d` 로 원복한다
(init 이 다시 돌아 깨끗한 스키마가 재적용된다).

| 파일 | 용도 |
|---|---|
| `20261202_hotrow_fk_toggle.sql` | 핫 로우(`users`·`product`) 참조 FK 를 일시 추가한다. FK 유무에 따른 처리량 차이를 측정하는 04단계 실험용. 왕복 검증 완료 (FK 8 → 16 → 8) |

```
적용   docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/experiment/<파일>
원복   docker compose down && docker compose up -d
```
