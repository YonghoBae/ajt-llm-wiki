#!/usr/bin/env bash
# QA 잔재를 DB 와 파일에서 함께 제거한다. 한쪽만 지우면 고아가 생기므로 한 단위로 묶는다.
#   ./tools/demo-data/cleanup.sh
set -euo pipefail

CONTAINER="${MYSQL_CONTAINER:-ajt-mysql}"
DB="${DST_DB:-ajt_demo}"

DEMO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$DEMO_DIR/../../.." && pwd)"
FILES="$REPO_ROOT/backend/build/ajt-demo-documents"

if [ "$DB" = "ajt" ] || [ "$DB" = "ajt_prod" ]; then
  echo "원본 DB 에는 실행하지 않는다: $DB" >&2
  exit 1
fi
if [ ! -d "$FILES" ]; then
  echo "복제본이 없다. 먼저 clone.sh 를 돌린다: $FILES" >&2
  exit 1
fi

q() {
  docker exec "$CONTAINER" bash -c \
    "mysql --default-character-set=utf8mb4 -uroot -p\$MYSQL_ROOT_PASSWORD -N -D $DB -e \"$1\"" \
    2>/dev/null
}
run() {
  docker exec "$CONTAINER" bash -c \
    "mysql --default-character-set=utf8mb4 -uroot -p\$MYSQL_ROOT_PASSWORD -D $DB -e \"$1\"" \
    2>&1 | grep -v 'Using a password' || true
}

# --- 1) 지울 문서 ID 를 먼저 모은다 (DB 를 지우기 전에 파일 경로가 필요하다) ---
ORPHAN_IDS="$(q "SELECT document_id FROM document WHERE JSON_LENGTH(document_wiki_refs) = 0 ORDER BY document_id")"
ORPHAN_N="$(echo "$ORPHAN_IDS" | sed '/^$/d' | wc -l | tr -d ' ')"
ADMIN_IDS="49 56 60 62"

echo "== 제거 대상"
echo "  고아 문서 ${ORPHAN_N}건: $(echo $ORPHAN_IDS | tr '\n' ' ')"
echo "  인용 없는 관리자 지시: $ADMIN_IDS"

if [ "$ORPHAN_N" -ne 26 ]; then
  echo "고아 문서가 예상(26건)과 다르다: ${ORPHAN_N}건. 계획의 전제가 깨졌으므로 멈춘다." >&2
  exit 1
fi

# --- 2) 샘플 위키 2건 ---
echo "== 샘플 위키 제거 (14, 15)"
run "DELETE FROM wiki_search_chunk WHERE wiki_id IN (14, 15);"
run "DELETE FROM wiki WHERE wiki_id IN (14, 15);"

# --- 3) 관리자 지시를 가리키는 위키 참조를 먼저 뺀다 ---
echo "== 위키 document_refs 정리 (11, 20, 24)"
run "UPDATE wiki SET document_refs = JSON_ARRAY(36)         WHERE wiki_id = 11;"
run "UPDATE wiki SET document_refs = JSON_ARRAY(48, 57, 63) WHERE wiki_id = 20;"
run "UPDATE wiki SET document_refs = JSON_ARRAY(55)         WHERE wiki_id = 24;"

# --- 4) 문서 행 제거 (고아 + 관리자 지시) ---
echo "== 문서 행 제거"
run "DELETE FROM document WHERE JSON_LENGTH(document_wiki_refs) = 0;"
run "DELETE FROM document WHERE document_id IN (49, 56, 60, 62);"

# --- 5) 진짜 중복 사본 통합 ---
#    이름도 크기도 같아 내용이 동일한 사본만 합친다. 같은 위키가 두 사본을 동시에
#    근거로 달고 있어 화면의 「근거 문서」에 같은 파일명이 두 번 뜬다.
#      01-service-rules-v1.docx (37755B) 23·25 -> 23 유지
#      02-side-gigs.md          (3381B)  28·32 -> 28 유지
#    03-service-rules-amendment.md 의 15(1033B)·42(3440B)는 합치지 않는다 —
#    크기가 다르고 위키 5의 각주가 양쪽에서 인용문을 끌어왔다. 합치면 근거가 끊긴다.
DUP_IDS="25 32"
echo "== 중복 사본 통합 (제거: $DUP_IDS)"
run "UPDATE wiki SET document_refs = JSON_ARRAY(13, 23, 46)                 WHERE wiki_id = 4;"
run "UPDATE wiki SET document_refs = JSON_ARRAY(15, 23, 24, 42, 46, 55, 59) WHERE wiki_id = 5;"
run "UPDATE wiki SET document_refs = JSON_ARRAY(28)                         WHERE wiki_id = 8;"
run "DELETE FROM document WHERE document_id IN (25, 32);"

# --- 6) 문서 소스 디렉터리 제거 ---
echo "== 문서 소스 파일 제거"
for id in $ORPHAN_IDS $ADMIN_IDS $DUP_IDS; do
  [ -z "$id" ] && continue
  find "$FILES" -type d -path "*/sources/$id" -prune -exec rm -rf {} + 2>/dev/null || true
done

# --- 7) 페이지 파일 제거 (샘플 2 + 고아 4) ---
echo "== 페이지 파일 제거"
for n in 1 2 6 7 14 15; do
  rm -f "$FILES/wiki/ALL/pages/$n.md"
done

# --- 8) 목차에서 샘플 위키 줄 제거 ---
echo "== 목차 정리"
INDEX="$FILES/wiki/ALL/index.md"
if [ -f "$INDEX" ]; then
  if sed --version >/dev/null 2>&1; then
    sed -i -E '/\(pages\/1[45]\.md\)/d' "$INDEX"       # GNU sed
  else
    sed -i '' -E '/\(pages\/1[45]\.md\)/d' "$INDEX"    # BSD sed (macOS)
  fi
fi

echo "== 완료"
