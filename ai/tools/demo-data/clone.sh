#!/usr/bin/env bash
# 로컬 ajt(DB)와 build/ajt-documents(파일)를 시연용 복제본으로 만든다.
# 원본은 읽기만 한다. 다시 실행하면 복제본을 버리고 처음부터 만든다.
#   ./tools/demo-data/clone.sh
set -euo pipefail

CONTAINER="${MYSQL_CONTAINER:-ajt-mysql}"
SRC_DB="${SRC_DB:-ajt}"
DST_DB="${DST_DB:-ajt_demo}"

DEMO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$DEMO_DIR/../../.." && pwd)"
SRC_FILES="$REPO_ROOT/backend/build/ajt-documents"
DST_FILES="$REPO_ROOT/backend/build/ajt-demo-documents"

if [ ! -d "$SRC_FILES" ]; then
  echo "원본 파일 루트가 없다: $SRC_FILES" >&2
  exit 1
fi

echo "== DB 복제: $SRC_DB -> $DST_DB"
docker exec "$CONTAINER" bash -c "
  set -e
  mysql -uroot -p\$MYSQL_ROOT_PASSWORD -e 'DROP DATABASE IF EXISTS \`$DST_DB\`'
  mysql -uroot -p\$MYSQL_ROOT_PASSWORD -e 'CREATE DATABASE \`$DST_DB\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci'
  mysqldump --default-character-set=utf8mb4 --single-transaction --routines --triggers \
    -uroot -p\$MYSQL_ROOT_PASSWORD '$SRC_DB' \
    | mysql --default-character-set=utf8mb4 -uroot -p\$MYSQL_ROOT_PASSWORD '$DST_DB'
" 2>&1 | grep -v 'Using a password' || true

echo "== 파일 복제: $SRC_FILES -> $DST_FILES"
rm -rf "$DST_FILES"
cp -a "$SRC_FILES" "$DST_FILES"

echo "== 완료"
echo "  DB   : $DST_DB"
echo "  파일 : $DST_FILES"
