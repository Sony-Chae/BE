# Git 협업 규칙

## 한눈에 보기

```
1. 이슈 생성      [FEAT] 상품 목록 조회 API          → #12
2. 브랜치 생성    develop 에서  feat/12-product-list
3. 작업 & 커밋    feat: 상품 목록 조회 API 추가
4. PR 생성        feat/12-product-list → develop,  본문에 "Closes #12"
5. 리뷰 후 머지   develop 에 머지, 작업 브랜치 삭제
```

- **모든 작업은 이슈부터 만들고 시작합니다.** 이슈 없는 브랜치나 PR은 만들지 않습니다.
- **PR은 항상 `develop` 으로 보냅니다.** `main` 에 직접 push 하거나 머지하지 않습니다.

---

## 브랜치

| 브랜치 | 용도 |
|---|---|
| `main` | 배포(릴리스) 브랜치. `develop` 에서만 머지 |
| `develop` | 개발 통합 브랜치. 모든 작업 PR 의 대상 |
| `{type}/{이슈번호}-{작업요약}` | 작업 브랜치. **항상 `develop` 에서 분기** |

작업 브랜치 이름 규칙

- `type` 은 아래 [타입 표](#타입) 의 소문자 (`feat`, `fix`, `refactor` ...)
- 작업 요약은 영어 소문자 + 하이픈(kebab-case)
- 예: `feat/12-product-list`, `fix/15-category-count`, `docs/3-git-convention`

```bash
git switch develop
git pull origin develop
git switch -c feat/12-product-list
```

> `#` 은 셸에서 주석으로 해석될 수 있어 브랜치 이름에는 쓰지 않고 숫자만 씁니다.

---

## 타입

이슈 제목, 브랜치, 커밋에서 같은 타입을 씁니다. 이슈에서는 `[대문자]`, 브랜치·커밋에서는 소문자입니다.

| 이슈 | 브랜치 / 커밋 | 언제 |
|---|---|---|
| `[FEAT]` | `feat` | 새 기능 |
| `[FIX]` | `fix` | 버그 수정 |
| `[REFACTOR]` | `refactor` | 동작 변경 없는 코드 구조 개선 |
| `[DOCS]` | `docs` | 문서 (README, docs/) |
| `[TEST]` | `test` | 테스트 코드 추가·수정 |
| `[CHORE]` | `chore` | 빌드 설정, 의존성, 환경 설정 등 |

---

## 이슈

GitHub 에서 **New issue → 타입별 템플릿 선택**으로 만듭니다. 제목 앞의 `[TYPE] ` 과 라벨, 본문 양식이 자동으로 채워집니다. (`.github/ISSUE_TEMPLATE/`)

제목: `[TYPE] 작업 내용` (한글)

```
[FEAT] 상품 목록 조회 API
[FIX] 카테고리 상품 수가 0으로 나오는 문제
[REFACTOR] 카테고리 응답 구조 분리
```

본문에는 아래 내용을 적습니다.

```markdown
## 작업 내용
- 무엇을, 왜 하는지

## 할 일
- [ ] 세부 작업 1
- [ ] 세부 작업 2

## 참고
- 관련 이슈, 링크, 스크린샷 (선택)
```

---

## 커밋 메시지

```
type: 변경 요약 (한글, 마침표 없이)

- 상세 내용 1 (선택)
- 상세 내용 2
```

예시 (실제 커밋)

```
feat: 상품·카테고리 DB 설계 및 HACCP 상품 데이터 적재

- category 테이블 추가: 대분류 11개 / 소분류 45개 2단계 (parent_id 자기참조)
- product 테이블 추가: category_id FK(소분류), API 원본 유형명은 raw_category 로 보관
```

```
refactor: 카테고리 트리 응답에서 소분류 children/depth 제거
```

- 첫 줄은 `type: ` 으로 시작하고 무엇이 바뀌었는지 한 줄로 씁니다.
- 본문은 필요할 때만, 첫 줄과 한 줄 띄우고 `-` 목록으로 씁니다.
- 커밋 하나에는 한 가지 목적의 변경만 담습니다.

---

## Pull Request

| 항목 | 규칙 |
|---|---|
| 대상(base) 브랜치 | `develop` |
| 제목 | `[TYPE] 작업 내용 (#이슈번호)` 예: `[FEAT] 상품 목록 조회 API (#12)` |
| 본문 | 맨 위에 `Closes #이슈번호` |

PR 을 만들면 본문에 아래 양식이 자동으로 채워집니다. (`.github/pull_request_template.md`) `Closes #` 뒤에 이슈 번호만 적으면 됩니다.

```markdown
Closes #12

## 작업 내용
- 변경한 내용 요약

## 확인 방법
- Swagger / curl 로 확인한 방법, 테스트 결과

## 참고 (선택)
- 리뷰어가 알아야 할 점, 스크린샷
```

### `Closes #이슈번호` 가 이슈를 자동으로 닫는 조건

GitHub 는 PR 이 **기본 브랜치(default branch)** 에 머지될 때만 `Closes #12` 로 이슈를 자동으로 닫습니다.
그래서 이 저장소는 **기본 브랜치를 `develop` 으로 설정**해 두었습니다. (Settings → General → Default branch)
이슈·PR 템플릿도 기본 브랜치에 있어야 적용되므로 이 설정은 바꾸지 않습니다.

### 머지

- 리뷰 승인 후 머지합니다.
- 머지한 작업 브랜치는 삭제합니다.
- 머지 후 로컬 정리:

```bash
git switch develop
git pull origin develop
git branch -d feat/12-product-list
```

---

## 커밋하면 안 되는 것

- `.env` (DB 비밀번호, `HACCP_SERVICE_KEY` 등 비밀 값). 이미 `.gitignore` 에 들어 있습니다.
  새 환경 변수를 추가하면 **값을 비운 채로 `.env.example` 에** 키만 추가합니다.
- `build/`, `.gradle/`, `.idea/` 등 빌드 산출물과 IDE 설정
