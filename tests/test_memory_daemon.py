import threading
import time
from types import SimpleNamespace

import pytest

import xv_cinematiq.memory_daemon as md
from xv_cinematiq.memory_daemon import ClaudeSupermemoryEngine


def text(t):
    return SimpleNamespace(type="text", text=t)


class FakeClient:
    def __init__(self, responses=None, fail=False):
        self.calls = []
        self.fail = fail
        self.responses = list(responses or [])
        self.beta = SimpleNamespace(messages=SimpleNamespace(create=self._create))

    def _create(self, **kwargs):
        self.calls.append(kwargs)
        if self.fail:
            raise RuntimeError("api down")
        if self.responses:
            return self.responses.pop(0)
        return SimpleNamespace(stop_reason="end_turn", content=[text(f"reply {len(self.calls)}")])


class Recorder:
    def __init__(self, fail_times=0):
        self.urls, self.bodies, self.fail_times = [], [], fail_times

    def __call__(self, url, data, token):
        if self.fail_times:
            self.fail_times -= 1
            raise OSError("network down")
        self.urls.append(url)
        self.bodies.append(data)


@pytest.fixture(autouse=True)
def key(monkeypatch):
    monkeypatch.setenv("SUPERMEMORY_API_KEY", "test")


def make(client=None, post=None, **kw):
    return ClaudeSupermemoryEngine(client=client or FakeClient(), post_fn=post or Recorder(), start_timer=False, **kw)


def test_flush_every_two_prompts():
    post = Recorder()
    eng = make(post=post)
    assert eng.send_prompt("a")["reply"] == "reply 1"
    assert post.urls == []
    eng.send_prompt("b")
    assert len(post.urls) == 1 and post.urls[0].endswith("/v3/documents")
    assert [m["role"] for m in eng.hydrated_context] == ["user", "assistant"] * 2
    assert eng.memory_buffer == []


def test_history_sent_to_claude():
    client = FakeClient()
    eng = make(client=client)
    for p in "abc":
        eng.send_prompt(p)
    msgs = client.calls[-1]["messages"]
    assert [m["content"] for m in msgs if m["role"] == "user"] == ["a", "b", "c"]
    assert all(set(m) == {"role", "content"} for m in msgs)
    assert client.calls[-1]["model"] == "claude-sonnet-5-5"


def test_timer_flush_keeps_unanswered_prompt():
    eng = make()
    eng.memory_buffer = [
        {"role": "user", "content": "a", "kind": "prompt", "awaiting_tools": False},
        {"role": "assistant", "content": "x", "kind": "assistant", "awaiting_tools": False},
        {"role": "user", "content": "pending", "kind": "prompt", "awaiting_tools": False},
    ]
    eng.flush()
    assert [e["content"] for e in eng.memory_buffer] == ["pending"]


def test_api_failure_does_not_corrupt_history():
    eng = make(client=FakeClient(fail=True))
    with pytest.raises(RuntimeError):
        eng.send_prompt("a")
    assert eng.memory_buffer == []


def test_refusal():
    eng = make(client=FakeClient([SimpleNamespace(stop_reason="refusal", content=[])]))
    assert eng.send_prompt("a")["refused"] is True
    assert eng.memory_buffer == []


def test_context_trim_starts_with_prompt(monkeypatch):
    monkeypatch.setattr(md, "MAX_CONTEXT_MESSAGES", 3)
    eng = make()
    for p in "abcd":
        eng.send_prompt(p)
    assert eng.hydrated_context[0]["kind"] == "prompt"


def test_no_key_keeps_batch_for_retry(monkeypatch):
    monkeypatch.delenv("SUPERMEMORY_API_KEY")
    post = Recorder()
    eng = make(post=post)
    eng.send_prompt("a")
    eng.send_prompt("b")
    assert post.urls == [] and len(eng.pending_sync["supermemory"]) == 4


def test_failed_sync_is_retried():
    post = Recorder(fail_times=1)
    eng = make(post=post)
    eng.send_prompt("a")
    eng.send_prompt("b")  # flush fails
    assert len(eng.pending_sync["supermemory"]) == 4
    assert eng.flush() is True  # retry succeeds with the kept batch
    assert len(post.bodies) == 1 and '"a"' in post.bodies[0]["content"]


def test_rejects_http_mirror():
    with pytest.raises(ValueError):
        make(fastio_sync_url="http://example.com/sync")
    with pytest.raises(ValueError):
        md._default_post("http://example.com", {}, "tok")


def test_redirects_refused():
    handler = md._NoRedirect()
    req = SimpleNamespace(full_url="https://api.supermemory.ai/v3/documents")
    for target in ("http://evil.example.com", "https://evil.example.com"):
        with pytest.raises(ValueError):
            handler.redirect_request(req, None, 302, "", {}, target)


def test_tool_use_preserved_and_continued():
    tool_block = SimpleNamespace(type="tool_use", id="tu_1", name="lookup", input={"q": "x"})
    client = FakeClient([
        SimpleNamespace(stop_reason="tool_use", content=[text("checking"), tool_block]),
        SimpleNamespace(stop_reason="end_turn", content=[text("done")]),
    ])
    eng = make(client=client)
    out = eng.send_prompt("find x", tools=[{"name": "lookup"}])
    assert out["tool_calls"] == [{"id": "tu_1", "name": "lookup", "input": {"q": "x"}}]
    assert eng.flush() is True and len(eng.memory_buffer) == 2  # open tool turn is not flushed
    with pytest.raises(RuntimeError):
        eng.send_prompt("new question")  # must answer the tool call first
    out = eng.send_tool_results([{"tool_use_id": "tu_1", "content": "42"}])
    assert client.calls[-1]["tools"] == [{"name": "lookup"}]  # tool list reused by default
    assert out["reply"] == "done"
    sent = client.calls[-1]["messages"]
    assert sent[1]["content"][1]["type"] == "tool_use"
    assert sent[2]["content"][0] == {"type": "tool_result", "tool_use_id": "tu_1", "content": "42"}


def test_shutdown_waits_for_inflight_sync():
    started, release = threading.Event(), threading.Event()
    done = []

    def slow_post(url, data, token):
        started.set()
        release.wait(5)
        done.append(url)

    eng = make(post=slow_post)
    eng.send_prompt("a")
    eng.memory_buffer.append({"role": "user", "content": "b", "kind": "prompt", "awaiting_tools": False})
    eng.memory_buffer.append({"role": "assistant", "content": "r", "kind": "assistant", "awaiting_tools": False})
    t = threading.Thread(target=eng.flush)
    t.start()
    started.wait(5)
    result = []
    s = threading.Thread(target=lambda: result.append(eng.shutdown()))
    s.start()
    time.sleep(0.2)
    assert result == []  # still waiting on the in-flight sync
    release.set()
    s.join(5)
    t.join(5)
    assert result == [True] and done


def test_failed_prompt_removed_by_identity():
    client = FakeClient()
    eng = make(client=client)
    eng.send_prompt("a")
    client.fail = True
    with pytest.raises(RuntimeError):
        eng.send_prompt("a")  # same text as the first prompt
    assert [e["kind"] for e in eng.memory_buffer] == ["prompt", "assistant"]


def test_shutdown_blocks_new_prompts():
    eng = make()
    assert eng.shutdown() is True
    with pytest.raises(RuntimeError):
        eng.send_prompt("late")


def test_tool_results_without_pending_call_rejected():
    eng = make()
    with pytest.raises(RuntimeError):
        eng.send_tool_results([{"tool_use_id": "x", "content": "1"}])


def test_concurrent_prompt_cannot_overwrite_tool_list():
    gate, entered = threading.Event(), threading.Event()
    tool_block = SimpleNamespace(type="tool_use", id="tu_1", name="lookup", input={})
    calls = []

    def create(**kw):
        calls.append(kw)
        if len(calls) == 1:
            entered.set()
            gate.wait(5)
            return SimpleNamespace(stop_reason="tool_use", content=[tool_block])
        return SimpleNamespace(stop_reason="end_turn", content=[text("ok")])

    client = SimpleNamespace(beta=SimpleNamespace(messages=SimpleNamespace(create=create)))
    eng = make(client=client)
    errors = []
    t1 = threading.Thread(target=lambda: eng.send_prompt("first", tools=[{"name": "lookup"}]))
    t1.start()
    entered.wait(5)

    def second():
        try:
            eng.send_prompt("second", tools=[{"name": "other"}])
        except RuntimeError as e:
            errors.append(e)

    t2 = threading.Thread(target=second)
    t2.start()
    time.sleep(0.1)
    gate.set()
    t1.join(5)
    t2.join(5)
    assert errors  # second prompt is refused once the first turn is waiting on tools
    eng.send_tool_results([{"tool_use_id": "tu_1", "content": "42"}])
    assert calls[-1]["tools"] == [{"name": "lookup"}]
