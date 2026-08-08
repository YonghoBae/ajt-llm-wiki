#!/usr/bin/env bash
# 시연 데이터의 정합성을 점검한다. 문제가 있으면 종료코드 1.
# 검사 항목은 모두 prod·로컬에서 실제로 발견된 사고에서 나왔다.
#   ./tools/demo-data/check.sh
set -uo pipefail

CONTAINER="${MYSQL_CONTAINER:-ajt-mysql}"
DB="${DST_DB:-ajt_demo}"

DEMO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$DEMO_DIR/../../.." && pwd)"
FILES="$REPO_ROOT/backend/build/ajt-demo-documents"

FAIL=0

q() {
  docker exec "$CONTAINER" bash -c \
    "mysql --default-character-set=utf8mb4 -uroot -p\$MYSQL_ROOT_PASSWORD -N -D $DB -e \"$1\"" \
    2>/dev/null
}

report() {  # report <제목> <결과>
  if [ -z "$2" ]; then
    echo "  OK   $1"
  else
    echo "  FAIL $1"
    echo "$2" | sed 's/^/         /'
    FAIL=1
  fi
}

echo "== 정합성 점검 ($DB)"

# 1. 위키가 가리키는 문서가 실재하는가
report "위키가 가리키는 문서가 실재한다" "$(q "
  SELECT CONCAT('위키 ', w.wiki_id, ' -> 없는 문서 ', j.did)
  FROM wiki w
  JOIN JSON_TABLE(w.document_refs, '\\\$[*]' COLUMNS (did BIGINT PATH '\\\$')) j
  LEFT JOIN document d ON d.document_id = j.did
  WHERE d.document_id IS NULL")"

# 2. 양방향 일치 — 문서가 가리키는 위키도 그 문서를 가리켜야 한다
report "문서와 위키의 참조가 양방향으로 맞는다" "$(q "
  SELECT CONCAT('문서 ', d.document_id, ' -> 위키 ', j.wid, ' (위키 쪽에 역참조 없음)')
  FROM document d
  JOIN JSON_TABLE(d.document_wiki_refs, '\\\$[*]' COLUMNS (wid BIGINT PATH '\\\$')) j
  JOIN wiki w ON w.wiki_id = j.wid
  WHERE NOT JSON_CONTAINS(w.document_refs, CAST(d.document_id AS JSON))")"

# 3. 중복 업로드 — 같은 스코프에 같은 파일명·같은 크기가 둘 이상
#    file_size 를 묶음 조건에 넣는 이유: 같은 파일명이어도 내용이 다르면 다른 문서다.
#    03-service-rules-amendment.md 는 sources/(간이판, 1033B)와 sources-realistic/(상세판,
#    3440B) 두 판본이 각각 업로드된 것이고, 위키 5의 각주가 양쪽에서 서로 다른 인용문을
#    끌어왔다. file_size 없이 파일명만으로 묶으면 이 둘을 중복으로 오판해 하나를 지우게
#    되고, 그러면 남은 판본에 없는 인용문의 각주 근거가 끊긴다.
report "중복 업로드가 없다" "$(q "
  SELECT CONCAT(scope_key, ' ', original_file_name, ' (', file_size, 'B) x', COUNT(*), ' (', GROUP_CONCAT(document_id ORDER BY document_id), ')')
  FROM document
  GROUP BY scope_key, original_file_name, file_size
  HAVING COUNT(*) > 1")"

# 4. 근거 문서가 없는 위키
report "근거 없는 위키가 없다" "$(q "
  SELECT CONCAT('위키 ', wiki_id, ' ', title)
  FROM wiki
  WHERE JSON_LENGTH(document_refs) = 0")"

# 5. DB 에 행이 없는 고아 페이지 파일
ORPHAN_PAGES=""
while IFS= read -r f; do
  rel="${f#$FILES/}"
  hit="$(q "SELECT 1 FROM wiki WHERE wiki_path = '$rel' LIMIT 1")"
  [ -z "$hit" ] && ORPHAN_PAGES="${ORPHAN_PAGES}${rel}"$'\n'
done < <(find "$FILES" -path '*/pages/*.md' 2>/dev/null)
report "고아 페이지 파일이 없다" "$(echo "$ORPHAN_PAGES" | sed '/^$/d')"

# 6. 각주가 인용하는 문서가 실재하는가
#    각주는 문서를 ID 가 아니라 파일명으로 인용한다. 중복 사본을 지울 때 그 파일명이
#    남은 문서에 하나도 없게 되면 근거가 끊긴다 — 이 검사가 그것을 잡는다.
CITED_MISSING=""
while IFS= read -r name; do
  [ -z "$name" ] && continue
  hit="$(q "SELECT 1 FROM document WHERE original_file_name = '$name' LIMIT 1")"
  [ -z "$hit" ] && CITED_MISSING="${CITED_MISSING}${name}"$'\n'
done < <(grep -rhoE '^\[\^[^]]+\]: [^,]+' "$FILES"/wiki/*/pages/*.md 2>/dev/null \
         | sed -E 's/^\[\^[^]]+\]: //' | sort -u)
report "각주가 인용하는 문서가 실재한다" "$(echo "$CITED_MISSING" | sed '/^$/d')"

# 지표 — 실패 조건이 아니다.
# 고아 문서는 결함이 아니다: 올리고 아직 변환하지 않은 문서는 정상적으로 고아다.
WIKIS=$(q "SELECT COUNT(*) FROM wiki")
DOCS=$(q "SELECT COUNT(*) FROM document")
MEMBERS=$(q "SELECT COUNT(*) FROM member")
ORPHAN_DOCS=$(q "SELECT COUNT(*) FROM document WHERE JSON_LENGTH(document_wiki_refs) = 0")
LINKS=$(grep -rhoE '\]\(pages/[^)]+\)' "$FILES"/wiki/*/pages/*.md 2>/dev/null | wc -l | tr -d ' ')
echo "-- 지표: 위키 $WIKIS · 문서 $DOCS · 계정 $MEMBERS · 아웃링크 $LINKS · 고아 문서 $ORPHAN_DOCS"

if [ "$FAIL" -eq 0 ]; then echo "== 통과"; else echo "== 실패"; fi
exit "$FAIL"
