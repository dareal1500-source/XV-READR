from types import SimpleNamespace

import pytest

from xv_cinematiq.memory_daemon import ClaudeSupermemoryEngine


class FakeClient:
    def __init__(self, fail=False, refuse=False):
        self.calls = []
        self.fail, self.refuse = fail, refuse
        self.beta = SimpleNamespace(messages=SimpleNamespace(create=self._create))

    def _create(self, **kwargs):
        self.calls.append(kwargs)
        if self.fail:
            raise RuntimeError("api down")
        if self.refuse:
            return SimpleNamespace(stop_reason="refusal", content=[])
        text = SimpleNamespace(type="text", text=f"reply {len(self.calls)}")
        return SimpleNamespace(stop_reason="end_turn", content=[SimpleNamespace(type="thinking"), text])


@pytest.fixture
def posts(monkeypatch):
    monkeypatch.setenv("SUPERMEMORY_API_KEY", "test")
    return []


def make(posts, client):
    return ClaudeSupermemoryEngine(client=client, post_fn=lambda u, d, t: posts.append(u), start_timer=False)


def test_flush_every_two_prompts(posts):
    eng = make(posts, FakeClient())
    assert eng.send_prompt("a")["reply"] == "reply 1"
    assert posts == []
    eng.send_prompt("b")
    assert len(posts) == 1 and posts[0].endswith("/v3/documents")
    assert [m["role"] for m in eng.hydrated_context] == ["user", "assistant"] * 2
    assert eng.memory_buffer == []


def test_history_sent_to_claude(posts):
    client = FakeClient()
    eng = make(posts, client)
    for p in "abc":
        eng.send_prompt(p)
    msgs = client.calls[-1]["messages"]
    assert [m["content"] for m in msgs if m["role"] == "user"] == ["a", "b", "c"]
    assert client.calls[-1]["model"] == "claude-sonnet-5-5"


def test_timer_flush_keeps_unanswered_prompt(posts):
    eng = make(posts, FakeClient())
    eng.memory_buffer = [
        {"role": "user", "content": "a"},
        {"role": "assistant", "content": "x"},
        {"role": "user", "content": "pending"},
    ]
    assert eng.flush() == 2
    assert eng.memory_buffer == [{"role": "user", "content": "pending"}]


def test_api_failure_does_not_corrupt_history(posts):
    eng = make(posts, FakeClient(fail=True))
    with pytest.raises(RuntimeError):
        eng.send_prompt("a")
    assert eng.memory_buffer == []


def test_refusal(posts):
    eng = make(posts, FakeClient(refuse=True))
    assert eng.send_prompt("a")["refused"] is True
    assert eng.memory_buffer == []


def test_context_trim_starts_with_user(posts, monkeypatch):
    import xv_cinematiq.memory_daemon as md

    monkeypatch.setattr(md, "MAX_CONTEXT_MESSAGES", 3)
    eng = make(posts, FakeClient())
    for p in "abcd":
        eng.send_prompt(p)
    assert eng.hydrated_context[0]["role"] == "user"


def test_no_key_skips_sync(monkeypatch):
    monkeypatch.delenv("SUPERMEMORY_API_KEY", raising=False)
    posts = []
    eng = make(posts, FakeClient())
    eng.send_prompt("a")
    eng.send_prompt("b")
    assert posts == []
