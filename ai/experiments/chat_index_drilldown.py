# -*- coding: utf-8 -*-
"""챗봇이 목차에서 페이지로 **바로** 들어가는지 잰다.

`chat_agent_sim.py` 의 짝이다. 그쪽은 질문 1건으로 배선이 살아 있는지 보고, 이쪽은 질문
여러 건으로 **에이전트가 어느 경로를 타는지** 본다.

## 무엇을 재나

`wiki_search` 의 검색 품질이 아니라 **경로**다. 채점에 LLM 을 쓰지 않는다 — 가짜 창구에
어떤 조회가 도달했는지만 보면 기계적으로 갈린다.

    목차 → content            direct    검색 없이 바로 들어갔다 (Karpathy 식)
    목차 → search → content   searched  검색을 거쳐 들어갔다
    목차 → search → (0건)     blocked   검색이 비어 아무것도 못 읽었다
    아무 조회도 없음           none      도구를 안 불렀다 (서버가 실패 처리한다)

`blocked` 가 지금 자연어 질의에서 나오는 모양이다. 목차에 정답 제목이 있는데도 검색이
0건이라 `wikiId` 를 못 얻고, `read_wiki` 를 못 불러 답을 못 한다.

## 왜 이 질의 11건인가

기본값(`--kind para`)은 **어휘 단절** 건만 남긴다 — 질의의 낱말이 정답 페이지 본문에 하나도
없는 것들이다. 제목과도 겹치지 않는다:

    쉬는 날 며칠 받나      ↔  연차 휴가
    월급 어떻게 정해지나    ↔  급여 체계
    다른 데서 알바해도 되나  ↔  겸업 규정

**글자를 맞추는 방법으로는 원리상 못 찾는다.** 2-gram 이든 BM25 든 마찬가지다. 뜻으로
고르는 수밖에 없고, 목차를 읽는 LLM 이 그것을 할 수 있는지가 이 측정의 전부다.

## 이 수치의 한계 — 하한이다

`corpus-ko` 페이지에는 frontmatter `description` 이 없어서 **목차가 제목만으로 만들어진다.**
운영 목차는 한 줄 요약을 함께 싣는다(편집 에이전트가 쓴다). 요약은 고르기를 쉽게 하므로,
여기서 나온 값은 운영의 **하한**이다 — 여기서 되면 운영에서도 된다. 여기서 안 되면 요약이
있었으면 됐을지는 이 코퍼스로 말할 수 없다.

요약을 지어내 채우지 않는다. 그것은 라벨을 한 사람이 쓴 문제를 한 겹 더 쌓는 것이다
(`corpus-ko/README.md` 「아직 안 된 것」).

## 왜 목차를 직접 렌더하나

`query_gateway` 는 목차를 **코퍼스의 `index.md` 파일 그대로** 내보낸다. 그 파일이 AI 작업
공간 형식(`pages/{16진수}.md`)이면 운영과 다른 것을 재게 된다. 운영 목차는 반영 때 Spring
이 렌더하고(`WikiIndex.render`) 링크에 **wikiId** 를 박는다:

    - [연차 규정](pages/7.md) — 연차 발생과 이월 기준

그래서 이 하네스가 게이트웨이의 wikiId 배정(파일명 순서 1..N)에 맞춰 같은 형식으로 직접
렌더한다. 이것이 맞지 않으면 측정 전체가 무효다.

## 쓰는 법

**AI 서버는 직접 띄운다** — 모델·런타임을 이 스크립트가 정하면 무엇으로 돌았는지 모르게
된다 (`chat_agent_sim.py` 와 같은 이유).

```bash
# 목차·코퍼스만 만들어 보기. AI 서버도 키도 필요 없다.
uv run python experiments/chat_index_drilldown.py --dry-run

# 실측
INTERNAL_API_KEY=k AI_RUNTIME=deepagents AI_MODEL=anthropic:claude-sonnet-5 \\
  ANTHROPIC_API_KEY=... ANTHROPIC_BASE_URL= \\
  AI_BACKEND_BASE_URL=http://127.0.0.1:8090 \\
  uv run python -m wiki_api.serve --port 8000 &

uv run python experiments/chat_index_drilldown.py \\
  --api http://127.0.0.1:8000 --key k --label before --out before.json
```

지침을 고친 뒤 `--label after --out after.json` 으로 한 번 더 돌려 나란히 본다.
"""

from __future__ import annotations

import argparse
import json
import re
import shutil
import sys
import tempfile
import threading
import time
import unicodedata
from pathlib import Path

import httpx

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from query_gateway import build_gateway  # noqa: E402

CORPUS_KO = HERE / "corpus-ko"
SCOPE = "ALL"
CAPABILITY = "cap-drilldown"
WORD_RE = re.compile(r"[0-9A-Za-z가-힣]+")


def nfc(text: str) -> str:
    return unicodedata.normalize("NFC", text)


def words(text: str) -> list[str]:
    return WORD_RE.findall(nfc(text))


class Watched:
    """창구에 도달한 조회를 기록한다. 채점의 유일한 근거다.

    `chat_agent_sim._Watched` 와 같은 ASGI 래퍼인데, 질문마다 끊어 보려고 `reset()` 을
    둔다.
    """

    def __init__(self, app):
        self.app = app
        self.paths: list[str] = []

    def reset(self) -> None:
        self.paths = []

    async def __call__(self, scope, receive, send):
        if scope["type"] == "http":
            query = scope.get("query_string", b"").decode()
            self.paths.append(scope["path"] + (f"?{query}" if query else ""))
        await self.app(scope, receive, send)


def build_corpus(destination: Path) -> None:
    """`corpus-ko/pages` 를 게이트웨이가 읽는 트리(`wiki/{scope}/pages`)로 옮긴다.

    채움 페이지(`d0NN`)도 전부 넣는다. 빼면 목차가 20줄로 줄어 고르기가 쉬워지고, 그
    수치는 운영을 말하지 않는다 (`corpus-ko/README.md` 「이것이 무엇이 아닌가」).
    """
    pages = destination / "wiki" / SCOPE / "pages"
    pages.mkdir(parents=True, exist_ok=True)
    for source in sorted((CORPUS_KO / "pages").glob("*.md")):
        shutil.copyfile(source, pages / source.name)


def render_index(state) -> tuple[str, dict[str, str]]:
    """운영과 같은 형식으로 목차를 만든다 — Spring `WikiIndex.render` 와 같은 줄 모양.

    돌려주는 둘째 값은 `페이지 파일 stem → wikiId` 다. 정답 라벨이 stem 이라 채점에 필요하다.
    """
    lines = ["# 목차", ""]
    wiki_id_of: dict[str, str] = {}
    for wiki_id, page in state.pages.items():
        stem = Path(page["wikiPath"]).stem
        wiki_id_of[stem] = wiki_id
        entry = f"- [{page['title']}](pages/{wiki_id}.md)"
        if page.get("summary"):
            entry += f" — {page['summary']}"
        lines.append(entry)
    return "\n".join(lines), wiki_id_of


def load_questions(kind: str, only_vocab_gap: bool) -> list[dict]:
    data = json.loads((CORPUS_KO / "queries.json").read_text(encoding="utf-8"))
    rows = data["dev"] + data["test"]
    if kind != "all":
        rows = [row for row in rows if row["kind"] == kind]
    if not only_vocab_gap:
        return rows

    # 어휘 단절 건만 남긴다 — 질의의 낱말이 정답 페이지에 하나도 없는 것들.
    # 글자 검색으로는 원리상 못 찾으므로, 목차 경로가 열렸는지를 가장 날카롭게 가른다.
    kept = []
    for row in rows:
        gold_text = nfc((CORPUS_KO / "pages" / f"{row['gold'][0]}.md")
                        .read_text(encoding="utf-8"))
        if not any(word in gold_text for word in words(row["query"])):
            kept.append(row)
    return kept


def classify(paths: list[str], gold_wiki_ids: set[str]) -> tuple[str, dict]:
    """도달한 조회만 보고 경로를 가른다. LLM 판정을 쓰지 않는다."""
    searched = any(path.startswith("/internal/v1/wiki-search") for path in paths)
    read_ids = {match.group(1) for path in paths
                if (match := re.match(r"/internal/v1/wikis/([^/]+)/content", path))}
    hit_gold = bool(read_ids & gold_wiki_ids)
    if not read_ids:
        verdict = "blocked" if searched else "none"
    elif not searched:
        verdict = "direct"
    else:
        verdict = "searched"
    return verdict, {"searched": searched, "readWikiIds": sorted(read_ids),
                     "hitGold": hit_gold}


def ask(api: str, key: str, question: str, index_markdown: str,
        question_id: int) -> tuple[int, dict | None, float]:
    body = {
        "questionId": str(9000 + question_id),
        "conversationId": f"drilldown-{question_id}",
        "question": question,
        "conversationMessages": [],
        "wikiIndexes": [{"scopeKey": SCOPE, "indexMarkdown": index_markdown,
                         "wikiCapability": CAPABILITY}],
    }
    started = time.monotonic()
    response = httpx.post(f"{api.rstrip('/')}/internal/v1/answers", json=body,
                          headers={"X-Internal-API-Key": key}, timeout=120)
    elapsed = time.monotonic() - started
    try:
        payload = response.json()
    except ValueError:
        payload = None
    return response.status_code, payload, elapsed


def serve(app, port: int) -> None:
    import uvicorn

    config = uvicorn.Config(app, host="127.0.0.1", port=port, log_level="warning")
    threading.Thread(target=uvicorn.Server(config).run, daemon=True).start()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--api", help="이미 떠 있는 AI 서버 주소")
    parser.add_argument("--key", help="INTERNAL_API_KEY")
    parser.add_argument("--gateway-port", type=int, default=8090)
    parser.add_argument("--kind", default="para", choices=["para", "exact", "all"])
    parser.add_argument("--all-queries", action="store_true",
                        help="어휘 단절 필터를 끄고 --kind 전체를 돈다")
    parser.add_argument("--limit", type=int, help="앞에서 N 건만")
    parser.add_argument("--label", default="run", help="결과에 붙일 이름 (before/after)")
    parser.add_argument("--out", type=Path, help="결과 JSON 을 쓸 파일")
    parser.add_argument("--dry-run", action="store_true",
                        help="목차와 질의만 찍고 끝낸다. AI 서버도 키도 필요 없다")
    args = parser.parse_args(argv)

    if not args.dry_run and not (args.api and args.key):
        parser.error("--api 와 --key 가 필요하다 (또는 --dry-run)")

    workdir = Path(tempfile.mkdtemp(prefix="drilldown-"))
    try:
        build_corpus(workdir)
        gateway = build_gateway(workdir, scope_key=SCOPE, capability=CAPABILITY,
                                api_key=args.key or "dry-run")
        index_markdown, wiki_id_of = render_index(gateway.state.gateway)
        # 창구도 같은 목차를 내도록 파일로 떨어뜨린다 — 에이전트가 read_wiki_index 로
        # 다시 읽었을 때 프롬프트에 실린 것과 달라지면 안 된다.
        (workdir / "wiki" / SCOPE / "index.md").write_text(index_markdown,
                                                           encoding="utf-8")

        questions = load_questions(args.kind, not args.all_queries)
        if args.limit:
            questions = questions[:args.limit]

        with_summary = sum(1 for page in gateway.state.gateway.pages.values()
                           if page.get("summary"))
        print(f"코퍼스 {len(wiki_id_of)}장 · 목차 {len(index_markdown)}자 "
              f"· 질의 {len(questions)}건 [{args.label}]")
        print(f"목차 항목 중 한 줄 요약이 있는 것: {with_summary}/{len(wiki_id_of)}"
              + ("  ← 제목만이라 운영보다 불리하다. 이 수치는 하한이다."
                 if with_summary == 0 else ""))

        if args.dry_run:
            print("\n--- 목차 앞 12줄 ---")
            print("\n".join(index_markdown.split("\n")[:12]))
            print("\n--- 질의와 정답 wikiId ---")
            for row in questions:
                ids = [wiki_id_of.get(g, "?") for g in row["gold"]]
                print(f"  {row['query']:<26} → {row['gold']} = wikiId {ids}")
            print("\ndry-run 이라 AI 서버를 부르지 않았다.")
            return 0

        watched = Watched(gateway)
        serve(watched, args.gateway_port)
        time.sleep(1.0)

        results = []
        for number, row in enumerate(questions, 1):
            watched.reset()
            status, payload, elapsed = ask(args.api, args.key, row["query"],
                                           index_markdown, number)
            gold_ids = {wiki_id_of[g] for g in row["gold"] if g in wiki_id_of}
            verdict, detail = classify(watched.paths, gold_ids)
            results.append({"query": row["query"], "gold": row["gold"],
                            "goldWikiIds": sorted(gold_ids), "status": status,
                            "verdict": verdict, "seconds": round(elapsed, 1),
                            "paths": list(watched.paths), **detail})
            mark = "O" if detail["hitGold"] else "X"
            print(f"{number:>3}. {mark} {verdict:<9} {elapsed:>5.1f}s  {row['query']}")

        total = len(results)
        hit = sum(1 for row in results if row["hitGold"])
        direct = sum(1 for row in results if row["verdict"] == "direct")
        blocked = sum(1 for row in results if row["verdict"] == "blocked")
        print(f"\n[{args.label}] 정답 본문 도달 {hit}/{total} · "
              f"목차에서 바로 {direct} · 검색에 막힘 {blocked}")

        if args.out:
            args.out.write_text(json.dumps(
                {"label": args.label, "total": total, "hitGold": hit,
                 "direct": direct, "blocked": blocked, "results": results},
                ensure_ascii=False, indent=2), encoding="utf-8")
            print(f"결과를 {args.out} 에 썼다.")
        return 0
    finally:
        shutil.rmtree(workdir, ignore_errors=True)


if __name__ == "__main__":
    raise SystemExit(main())
