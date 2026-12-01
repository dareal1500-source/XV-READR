"""
XV CINEMATIQ - CLAUDE.AI API ASSISTANT & DUAL-TRIGGER MEMORY DAEMON
Synchronizes memory to Supermemory (and optional mirrors) every 2 prompts OR 20 seconds.
Copyright (c) 2026 XV Industries LLC. All Rights Reserved.

Keys come from environment variables, never from code:
  ANTHROPIC_API_KEY, SUPERMEMORY_API_KEY, FASTIO_API_KEY (optional)
"""

import json
import logging
import os
import threading
import time
from typing import Any, Callable, Dict, List, Optional
from urllib import request
from urllib.parse import urlparse

logging.basicConfig(level=logging.INFO, format="%(asctime)s [%(levelname)s] %(message)s")
logger = logging.getLogger("ClaudeMemoryDaemon")

# claude-sonnet-4-20250514 was retired on 2026-06-15; Sonnet 5.5 is the current Sonnet.
DEFAULT_MODEL = "claude-sonnet-5-5"
SUPERMEMORY_URL = "https://api.supermemory.ai/v3/documents"
FLUSH_EVERY_PROMPTS = 2
FLUSH_EVERY_SECONDS = 20.0
MAX_CONTEXT_MESSAGES = 40
SYSTEM_PROMPT = (
    "You are the XV Cinematiq Creator Supreme AI Assistant. Maintain continuity "
    "across scripts, character bibles, Make.com webhooks, and e-commerce dropshipping workflows."
)

PostFn = Callable[[str, Dict[str, Any], str], None]


def _require_https(url: str) -> None:
    if urlparse(url).scheme != "https":
        raise ValueError(f"Refusing to send credentials over non-HTTPS URL: {url}")


class _NoRedirect(request.HTTPRedirectHandler):
    """Refuses every redirect: urllib would resend the Authorization header to the new
    location, which could hand the bearer token to another site or over plain HTTP."""

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError(f"Refusing redirect from {req.full_url} to {newurl}; sync URLs must not redirect.")


_opener = request.build_opener(_NoRedirect)


def _default_post(url: str, data: Dict[str, Any], token: str) -> None:
    _require_https(url)
    req = request.Request(
        url,
        data=json.dumps(data).encode("utf-8"),
        headers={"Content-Type": "application/json", "Authorization": f"Bearer {token}"},
        method="POST",
    )
    with _opener.open(req, timeout=5) as resp:
        resp.read()


def _block_to_dict(block: Any) -> Dict[str, Any]:
    if hasattr(block, "model_dump"):
        return block.model_dump(mode="json", exclude_none=True)
    return {k: v for k, v in vars(block).items() if v is not None}


class ClaudeSupermemoryEngine:
    def __init__(
        self,
        model: str = DEFAULT_MODEL,
        fastio_sync_url: Optional[str] = None,
        client: Any = None,
        post_fn: PostFn = _default_post,
        start_timer: bool = True,
    ):
        self.model = model
        self.supermemory_api_key = os.environ.get("SUPERMEMORY_API_KEY", "")
        self.fastio_api_key = os.environ.get("FASTIO_API_KEY", "")
        # Fast.io has no confirmed "sync" endpoint; leave unset until one is verified.
        if fastio_sync_url:
            _require_https(fastio_sync_url)
        self.fastio_sync_url = fastio_sync_url
        self._post = post_fn

        if client is None:
            import anthropic  # reads ANTHROPIC_API_KEY from the environment

            client = anthropic.Anthropic()
        self.client = client

        self.prompt_counter = 0
        self.last_flush_timestamp = time.time()
        # Each entry: {"role", "content", "kind": prompt|tool_result|assistant, "awaiting_tools": bool}
        self.memory_buffer: List[Dict[str, Any]] = []
        self.hydrated_context: List[Dict[str, Any]] = []  # same entry shape as memory_buffer
        # Entries flushed locally but not yet acknowledged by each destination.
        self.pending_sync: Dict[str, List[Dict[str, Any]]] = {"supermemory": [], "fastio": []}
        self.lock = threading.Lock()  # guards buffer/context/counters
        self.sync_lock = threading.Lock()  # one remote sync at a time; shutdown waits on it
        self.send_lock = threading.Lock()  # one Claude request at a time, so turns never interleave
        self._tools: Optional[List[Dict[str, Any]]] = None  # last tool list, reused for tool results
        self._closed = False
        self._stop = threading.Event()

        self.daemon_thread: Optional[threading.Thread] = None
        if start_timer:
            self.daemon_thread = threading.Thread(target=self._timer_loop, daemon=True)
            self.daemon_thread.start()

    # ---------- memory flushing ----------

    def _timer_loop(self) -> None:
        """Background watcher enforcing a memory flush every 20 seconds."""
        while not self._stop.wait(1.0):
            if time.time() - self.last_flush_timestamp >= FLUSH_EVERY_SECONDS:
                self.flush()

    def _take_complete_turns_locked(self) -> List[Dict[str, Any]]:
        """Removes entries up to the last finished assistant reply; an open turn stays buffered."""
        end = 0
        for i, e in enumerate(self.memory_buffer):
            if e["kind"] == "assistant" and not e["awaiting_tools"]:
                end = i + 1
        taken, self.memory_buffer = self.memory_buffer[:end], self.memory_buffer[end:]
        return taken

    def flush(self) -> bool:
        """Moves finished turns into context and syncs them. Returns True if nothing is left unsynced."""
        with self.lock:
            entries = self._take_complete_turns_locked()
            self.prompt_counter = 0
            self.last_flush_timestamp = time.time()
            if entries:
                self.hydrated_context.extend(entries)
                self._trim_context_locked()

        # Network calls happen outside the main lock so prompts are never blocked by a slow sync.
        with self.sync_lock:
            if entries:
                for dest in self.pending_sync:
                    self.pending_sync[dest].extend(entries)
            self._sync_destination("supermemory", SUPERMEMORY_URL, self.supermemory_api_key,
                                   lambda snap: {"content": json.dumps(snap), "metadata": {"platform": "XV_Cinematiq"}})
            if self.fastio_sync_url:
                self._sync_destination("fastio", self.fastio_sync_url, self.fastio_api_key,
                                       lambda snap: {"workspace": "xv-cinematiq-memory", "snapshot": snap})
            else:
                self.pending_sync["fastio"].clear()
            # TODO: S3 archive is not built yet (needs boto3 + bucket credentials).
            return not any(self.pending_sync.values())

    def _trim_context_locked(self) -> None:
        ctx = self.hydrated_context
        start = max(0, len(ctx) - MAX_CONTEXT_MESSAGES)
        # History must start with a plain user prompt, not an assistant turn or a tool result.
        while start < len(ctx) and ctx[start]["kind"] != "prompt":
            start += 1
        self.hydrated_context = ctx[start:]

    def _sync_destination(self, dest: str, url: str, token: str, build: Callable[[Dict[str, Any]], Dict[str, Any]]) -> None:
        batch = self.pending_sync[dest]
        if not batch:
            return
        if not token:
            logger.warning(f"Skipped {dest} sync: no API key set. {len(batch)} entries kept for retry.")
            return
        snapshot = {
            "timestamp": time.time(),
            "entries": [{"role": e["role"], "content": e["content"]} for e in batch],
        }
        try:
            self._post(url, build(snapshot), token)
        except Exception as exc:
            logger.warning(f"{dest} sync failed ({exc}); {len(batch)} entries kept for retry.")
            return
        batch.clear()
        logger.info(f"{dest} sync complete.")

    # ---------- Claude ----------

    def send_prompt(self, user_prompt: str, tools: Optional[List[Dict[str, Any]]] = None) -> Dict[str, Any]:
        """Sends a prompt to Claude with memory context. Flushes memory every 2 prompts."""
        return self._send({"role": "user", "content": user_prompt, "kind": "prompt", "awaiting_tools": False}, tools)

    def send_tool_results(self, results: List[Dict[str, Any]], tools: Optional[List[Dict[str, Any]]] = None) -> Dict[str, Any]:
        """Continues a turn after Claude asked for tools.

        results: [{"tool_use_id": ..., "content": "...", "is_error": False}, ...] — one per tool call, all together.
        tools defaults to the tool list from the request that asked for them.
        """
        blocks = [{"type": "tool_result", **r} for r in results]
        return self._send({"role": "user", "content": blocks, "kind": "tool_result", "awaiting_tools": False}, tools)

    def _send(self, entry: Dict[str, Any], tools: Optional[List[Dict[str, Any]]]) -> Dict[str, Any]:
        # Every state check and the tool-list choice happen under send_lock, so a concurrent
        # prompt cannot slip in between a tool call and its results.
        with self.send_lock:
            if self._closed:
                raise RuntimeError("Engine is shut down.")
            with self.lock:
                awaiting = bool(self.memory_buffer) and self.memory_buffer[-1].get("awaiting_tools")
            if entry["kind"] == "prompt" and awaiting:
                raise RuntimeError("Claude is waiting for tool results; call send_tool_results() first.")
            if entry["kind"] == "tool_result":
                if not awaiting:
                    raise RuntimeError("No tool call is waiting for results.")
                if tools is None:
                    tools = self._tools
            self._tools = tools
            return self._send_locked(entry, tools)

    def _send_locked(self, entry: Dict[str, Any], tools: Optional[List[Dict[str, Any]]]) -> Dict[str, Any]:
        with self.lock:
            self.memory_buffer.append(entry)
            messages = [
                {"role": m["role"], "content": m["content"]} for m in self.hydrated_context + self.memory_buffer
            ]

        kwargs: Dict[str, Any] = {
            "model": self.model,
            "max_tokens": 16000,
            "system": SYSTEM_PROMPT,
            "messages": messages,
            "betas": ["server-side-fallback-2026-07-01"],
            "fallbacks": "default",
        }
        if tools:
            kwargs["tools"] = tools

        def rollback() -> None:
            with self.lock:  # remove this exact object, not an earlier equal-looking prompt
                self.memory_buffer = [e for e in self.memory_buffer if e is not entry]

        try:
            response = self.client.beta.messages.create(**kwargs)
        except Exception:
            rollback()  # keep history valid for the next call
            raise

        if response.stop_reason == "refusal":
            rollback()
            return {"reply": "", "refused": True, "tool_calls": [], "prompt_count_since_flush": self.prompt_counter}

        content = [_block_to_dict(b) for b in response.content]
        reply = "".join(b.get("text", "") for b in content if b.get("type") == "text")
        tool_calls = [
            {"id": b["id"], "name": b["name"], "input": b.get("input", {})}
            for b in content if b.get("type") == "tool_use"
        ]

        with self.lock:
            self.memory_buffer.append(
                {"role": "assistant", "content": content, "kind": "assistant", "awaiting_tools": bool(tool_calls)}
            )
            if not tool_calls:
                self.prompt_counter += 1
            count = self.prompt_counter
        if count >= FLUSH_EVERY_PROMPTS:
            logger.info("2-prompt threshold reached. Flushing memory...")
            self.flush()

        return {
            "reply": reply,
            "tool_calls": tool_calls,  # run these, then call send_tool_results()
            "stop_reason": response.stop_reason,
            "prompt_count_since_flush": self.prompt_counter,
        }

    def shutdown(self) -> bool:
        """Stops new prompts, waits for an in-flight request and sync, then flushes.

        Returns False if data is still unsynced or a tool turn was left unfinished.
        """
        with self.send_lock:  # waits for an active Claude request to finish
            self._closed = True
        self._stop.set()
        if self.daemon_thread:
            self.daemon_thread.join()
        synced = self.flush()  # flush() takes sync_lock, so it waits for an active timer sync
        unfinished = len(self.memory_buffer)
        if not synced or unfinished:
            logger.warning("Shutdown incomplete: unsynced=%s, unfinished turn entries=%d",
                           {k: len(v) for k, v in self.pending_sync.items()}, unfinished)
        return synced and not unfinished
