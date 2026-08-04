"""관리자에게 보내는 에이전트 답변에서 내부 용어가 새는 것을 마지막에 한 번 더 막는다.

`edit_instruction`·`ingest_instruction`(`base.py`)이 이미 "비개발자 용어로 쓰라"고 강하게
지시하지만, 모델이 그 지시를 어기고 lint 도구가 돌려주는 어휘(error·warn)나 내부 파일
경로(`pages/xxxx.md`, `document-N`)를 답변에 그대로 옮기는 사례가 실측으로 확인됐다
(2026-08-04, S15P11B106-243 검증 중). 프롬프트 지시는 확률적이라 100%를 보장하지 않으므로,
이 모듈은 그 지시가 새어나간 경우를 잡는 마지막 안전망이다 — 정규식 기반이라 비용이 없고,
애매하면 손대지 않는다(과잉 삭제가 과소 삭제보다 위험하다: 진짜 답변 내용을 지우면 관리자가
무엇이 바뀌었는지 아예 모르게 된다).
"""

from __future__ import annotations

import re

# 잡소리 문단 판별 키워드. 대소문자 구분 없이, 첫 문단에 하나라도 있으면 그 문단을 버린다.
#
# **영어 표현이 함께 있어야 한다.** 지시문이 한국어로 쓰여 있어도 모델이 어려운 상황(할 일이
# 없거나 요청을 거절해야 할 때)에서 영어로 빠지는 것을 하네스 실측으로 확인했다
# (2026-08-04, 6회 중 2회). 한국어 키워드만 있으면 "Everything checks out fine" 같은
# 문단이 판별을 그대로 빠져나간다 — 지시문이 금지한 「점검이 끝났다는 말로 시작」 그 자체인데도.
_JARGON_KEYWORDS = (
    # 도구·내부 어휘 (언어 무관)
    "error", "warn", "lint",
    # 한국어 점검 표현
    "오류", "에러", "검증", "통과", "확인 완료",
    # 영어 점검 표현. 관리자에게 보내는 답변이 영어인 것 자체가 이미 잘못이지만, 그때도
    # 최소한 점검 서술은 걷어낸다.
    "checks out", "no changes", "no net changes", "nothing more needed",
    "no issues", "all good", "verified", "validation", "successfully completed",
)
_JARGON_RE = re.compile("|".join(re.escape(k) for k in _JARGON_KEYWORDS), re.IGNORECASE)

# 첫 문단과 나머지를 가르는 경계: 빈 줄(문단 구분) 또는 `---` 구분선.
_PARAGRAPH_BREAK_RE = re.compile(r"\n\s*(?:---\s*)?\n")

# 내부 파일 주소. 백틱·괄호로 감싸는 경우가 많아 그것도 함께 지운다.
_INTERNAL_ADDRESS_RE = re.compile(
    r"[`(]?\b(?:pages|sources)/[\w\-./]+\.md\b[`)]?"
    r"|[`(]?\bdocument-\d+\b[`)]?",
)

# 목차 파일만은 지우지 않고 바꿔치기한다. 지우면 문장의 주어가 사라진다 — 실측에서
# `document-32` 를 지웠더니 "기존 각주 전체가 (존재하지 않는 ID)를 참조하고 있어" 처럼
# 무엇이 참조하는지가 사라졌다. 목차는 관리자가 화면에서 실제로 보는 것이라 부를 이름이 있다.
_INDEX_FILE_RE = re.compile(r"[`(]?\bindex\.md\b[`)]?")
_INDEX_REPLACEMENT = "목차"


def sanitize_admin_reply(text: str) -> str:
    """관리자 채팅에 실어 보내기 직전의 에이전트 답변을 정리한다.

    1. 첫 문단이 잡소리 키워드를 포함하면 그 문단째 버린다(나머지는 그대로 둔다).
    2. `index.md` 는 「목차」로 바꾼다 — 지우면 문장이 깨지고, 관리자는 목차를 화면에서 본다.
    3. 남은 텍스트에서 내부 파일 주소(`pages/*.md`·`document-N` 등) 토큰을 지운다.

    빈 텍스트나 잡소리 문단이 전부인 경우는 원문을 그대로 돌려준다 — 지울수록 안전한 게
    아니라, 관리자에게 아무 답도 못 보여주는 게 더 나쁘다.
    """
    if not text:
        return text

    stripped = text
    match = _PARAGRAPH_BREAK_RE.search(text)
    if match:
        first_paragraph = text[:match.start()]
        rest = text[match.end():]
        if _JARGON_RE.search(first_paragraph) and rest.strip():
            stripped = rest

    cleaned = _INDEX_FILE_RE.sub(_INDEX_REPLACEMENT, stripped)
    cleaned = _INTERNAL_ADDRESS_RE.sub("", cleaned)
    cleaned = re.sub(r"[ \t]{2,}", " ", cleaned)
    cleaned = re.sub(r"\n{3,}", "\n\n", cleaned).strip()
    return cleaned or text
