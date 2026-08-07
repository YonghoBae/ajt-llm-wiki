"""문맥 압축 미들웨어 — 트리거를 34K 하나로 고정한다.

deepagents 는 기본으로 요약 미들웨어를 넣지만 트리거가 170K/0.85 다. 그 값은 두 겹으로
높다 — 게이트웨이(GMS)의 요청 크기벽(~42K)보다 높고, 직접 API 에서도 한국어 근사 카운터의
4배 과소평가 때문에(근사 170K ≈ 실 680K) 컨텍스트 초과 죽음이 압축보다 먼저 온다.
그래서 프로바이더 무관 34K 다. 한때 있던 프로바이더별 분기의 번복 경위는 spec 의
2026-08-07 절에 있다.

`spec: docs/superpowers/specs/2026-08-02-gms-context-compaction-design.md`
"""

import tempfile

import pytest

pytest.importorskip("deepagents")

from deepagents.backends import FilesystemBackend  # noqa: E402

from agent_runtime.deep_agents import DeepAgentsRuntime  # noqa: E402


def _runtime(base_url="http://gms.example/anthropic"):
    return DeepAgentsRuntime(
        model="anthropic:claude-sonnet-4-6",
        credentials={"anthropic": ("test-key", base_url)},
    )


def _backend():
    return FilesystemBackend(root_dir=tempfile.mkdtemp(), virtual_mode=True)


def test_34K에서_터지고_최근_6메시지를_남긴다():
    from deepagents.middleware.summarization import SummarizationMiddleware

    mw = _runtime()._summarization_middleware(_backend())

    # 기본 요약(같은 base 클래스)을 프로필에서 정확-타입으로 뺄 때 살아남도록, 이건 base 의
    # **서브클래스**(다른 타입)여야 한다.
    assert isinstance(mw, SummarizationMiddleware)
    assert type(mw) is not SummarizationMiddleware
    assert mw._lc_helper.trigger == ("tokens", 34000)
    assert mw._lc_helper.keep == ("messages", 6)


@pytest.mark.parametrize("base_url", [
    "",                                    # SDK 기본 엔드포인트 = 직접 API
    "https://api.anthropic.com",           # 직접 API 도 34K — 한국어 근사 4배 과소평가 때문
    "http://gms.example/anthropic",        # 게이트웨이
    "https://openrouter.example/v1",       # 모르는 호스트
])
def test_트리거는_프로바이더와_무관하게_34K다(base_url):
    mw = _runtime(base_url)._summarization_middleware(_backend())

    # 직접 API 에서 170K(근사)를 쓰던 분기는 번복됐다 — 근사 170K 는 한국어 실토큰 ~680K 라
    # 컨텍스트(200K) 초과 죽음이 압축보다 먼저 왔다. spec 2026-08-07 절 참조.
    assert mw._lc_helper.trigger == ("tokens", 34000)
    assert mw._lc_helper.keep == ("messages", 6)


def test_요약은_haiku로_돈다():
    mw = _runtime()._summarization_middleware(_backend())

    # 요약 콜 자체를 싸게 — FAST 티어(haiku)로.
    model = mw._lc_helper.model
    name = getattr(model, "model", None) or getattr(model, "model_name", "")
    assert "haiku" in str(name)
