"""위키 경로의 턴 상한 — 상한 도달을 고장과 구분한다 (2026-08-06).

챗봇 경로(`_run_with_tools`)는 `ModelCallLimitMiddleware(exit_behavior="error")` 를 달고
그 이유를 주석에 적어 뒀다: *"`recursion_limit` 만 쓰면 GraphRecursionError 가 나고 그것이
일반 예외로 잡혀 「모델 호출 실패」로 뭉개진다"*. **위키 경로에는 그것이 없었다.**

그 결과 두 가지가 어긋나 있었다.

1. 2026-08-06 01:00 실패가 `except Exception` 으로 떨어져 상한 도달이 아니라 고장처럼
   보고됐다 (`GraphRecursionError (마지막 도달 단계: search)`).
2. 실효 상한이 의도의 2/3 였다. `recursion_limit = MAX_TURNS * 2` 인데 자식 실행의 턴당
   superstep 이 3개다(`model` · `TodoListMiddleware.after_model` · `tools`). 두 실패
   트레이스 모두 `MAX_TURNS`(60)가 아니라 **모델 호출 40회**에서 끊겼다 — 120/3 이다.
"""

import pytest

pytest.importorskip("deepagents")

from agent_runtime.deep_agents import (  # noqa: E402
    MAX_TURNS,
    RECURSION_LIMIT_PER_TURN,
    turn_limit_middleware,
)


def test_턴당_superstep_을_실측값으로_잡는다():
    """`model` · `TodoListMiddleware.after_model` · `tools` 로 3개다.

    2 였을 때 실효 상한이 `MAX_TURNS` 의 2/3 였다. 여유를 두어 미들웨어가 먼저 걸리게 한다 —
    `recursion_limit` 은 이제 백스톱이지 상한이 아니다.
    """
    assert RECURSION_LIMIT_PER_TURN >= 3


def test_recursion_limit_이_미들웨어_상한보다_넉넉하다():
    """미들웨어가 먼저 걸려야 상한 도달이 이름을 갖는다.

    `recursion_limit` 이 먼저 걸리면 `GraphRecursionError` 가 나고 그것은 고장으로 뭉개진다.
    """
    assert MAX_TURNS * RECURSION_LIMIT_PER_TURN > MAX_TURNS * 3


def test_위키_경로도_턴_상한_미들웨어를_만든다():
    from langchain.agents.middleware import ModelCallLimitMiddleware

    mw = turn_limit_middleware()

    assert isinstance(mw, ModelCallLimitMiddleware)


def test_상한_도달은_정상종료가_아니라_예외다():
    """`exit_behavior="end"` 는 영어 안내문을 마지막 AI 메시지로 끼워 정상 종료처럼 끝낸다.

    위키 경로에서 그러면 그 문장이 관리자에게 나가는 작업 요약이 될 수 있다.
    """
    mw = turn_limit_middleware()

    assert getattr(mw, "exit_behavior", None) == "error"
