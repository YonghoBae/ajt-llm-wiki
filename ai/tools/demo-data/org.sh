#!/usr/bin/env bash
# 조직 재구성 SQL 을 ajt_demo 에 적용한다.
#   ./tools/demo-data/org.sh
set -euo pipefail

CONTAINER="${MYSQL_CONTAINER:-ajt-mysql}"
DB="${DST_DB:-ajt_demo}"

DEMO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SQL="$DEMO_DIR/org.sql"

# 안전장치 — SQL 안에서는 못 한다 (MySQL 이 IF() 의 미평가 분기도 파싱 시점에 해석한다)
if [ "$DB" = "ajt" ] || [ "$DB" = "ajt_prod" ]; then
  echo "원본 DB 에는 실행하지 않는다: $DB" >&2
  exit 1
fi
if [ ! -f "$SQL" ]; then
  echo "org.sql 이 없다: $SQL" >&2
  exit 1
fi

echo "== 조직 재구성 적용: $DB"
if out="$(docker exec -i "$CONTAINER" bash -c \
  "mysql --default-character-set=utf8mb4 -uroot -p\$MYSQL_ROOT_PASSWORD $DB" \
  < "$SQL" 2>&1)"; then
  rc=0
else
  rc=$?
fi
echo "$out" | grep -v 'Using a password' || true
if [ "$rc" -ne 0 ]; then
  echo "org.sql 적용 실패 (종료 코드 $rc)" >&2
  exit "$rc"
fi

echo "== 완료"
