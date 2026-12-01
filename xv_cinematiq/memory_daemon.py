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


def _default_post(url: str, data: Dict[str, Any], token: str) -> None:
    req = request.Request(
        url,
        data=json.dumps(data).encode("utf-8"),
        headers={"Content-Type": "application/json", "Authorization": f"Bearer {token}"},
        method="POST",
    )
    with request.urlopen(req, timeout=5) as resp:
        resp.read()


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
        self.fastio_sync_url = fastio_sync_url
        self._post = post_fn

        if client is None:
            import anthropic  # reads ANTHROPIC_API_KEY from the environment

            client = anthropic.Anthropic()
        self.client = client

        self.prompt_counter = 0
        self.last_flush_timestamp = time.time()
        self.memory_buffer: List[Dict[str, Any]] = []
        self.hydrated_context: List[Dict[str, str]] = []
        self.lock = threading.Lock()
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
        """Removes finished user/assistant pairs from the buffer; leaves an unanswered prompt."""
        n = len(self.memory_buffer)
        if n and self.memory_buffer[-1]["role"] == "user":
            n -= 1
        taken, self.memory_buffer = self.memory_buffer[:n], self.memory_buffer[n:]
        return taken

    def flush(self) -> int:
        """Moves finished turns into context and pushes them to remote memory. Returns entries flushed."""
        with self.lock:
            entries = self._take_complete_turns_locked()
            self.prompt_counter = 0
            self.last_flush_timestamp = time.time()
            if not entries:
                return 0
            self.hydrated_context.extend({"role": e["role"], "content": e["content"]} for e in entries)
            ctx = self.hydrated_context[-MAX_CONTEXT_MESSAGES:]
            while ctx and ctx[0]["role"] != "user":  # the API needs history to start with a user turn
                ctx = ctx[1:]
            self.hydrated_context = ctx

        # Network calls happen outside the lock so prompts are never blocked by a slow sync.
        snapshot = {"timestamp": time.time(), "entries": entries}
        self._safe_post(
            SUPERMEMORY_URL,
            {"content": json.dumps(snapshot), "metadata": {"platform": "XV_Cinematiq"}},
            self.supermemory_api_key,
        )
        if self.fastio_sync_url:
            self._safe_post(
                self.fastio_sync_url,
                {"workspace": "xv-cinematiq-memory", "snapshot": snapshot},
                self.fastio_api_key,
            )
        # TODO: S3 archive is not built yet (needs boto3 + bucket credentials).
        logger.info(f"Memory flush complete: {len(entries)} entries.")
        return len(entries)

    def _safe_post(self, url: str, data: Dict[str, Any], token: str) -> None:
        if not token:
            logger.warning(f"Skipped sync to {url}: no API key set.")
            return
        try:
            self._post(url, data, token)
        except Exception as exc:
            logger.warning(f"Remote sync warning for {url}: {exc}")

    # ---------- Claude ----------

    def send_prompt(self, user_prompt: str, tools: Optional[List[Dict[str, Any]]] = None) -> Dict[str, Any]:
        """Sends a prompt to Claude with memory context. Flushes memory every 2 prompts."""
        entry = {"role": "user", "content": user_prompt, "ts": time.time()}
        with self.lock:
            self.memory_buffer.append(entry)
            messages = self.hydrated_context + [
                {"role": m["role"], "content": m["content"]} for m in self.memory_buffer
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

        try:
            response = self.client.beta.messages.create(**kwargs)
        except Exception:
            with self.lock:  # drop the unanswered prompt so history stays valid
                if entry in self.memory_buffer:
                    self.memory_buffer.remove(entry)
            raise

        if response.stop_reason == "refusal":
            with self.lock:
                if entry in self.memory_buffer:
                    self.memory_buffer.remove(entry)
            return {"reply": "", "refused": True, "prompt_count_since_flush": self.prompt_counter}

        reply = "".join(b.text for b in response.content if b.type == "text")

        with self.lock:
            self.memory_buffer.append({"role": "assistant", "content": reply, "ts": time.time()})
            self.prompt_counter += 1
            count = self.prompt_counter
        if count >= FLUSH_EVERY_PROMPTS:
            logger.info("2-prompt threshold reached. Flushing memory...")
            self.flush()

        return {"reply": reply, "stop_reason": response.stop_reason, "prompt_count_since_flush": self.prompt_counter}

    def shutdown(self) -> None:
        self._stop.set()
        if self.daemon_thread:
            self.daemon_thread.join(timeout=2)
        self.flush()
