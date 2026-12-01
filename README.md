# XV-READR

**XV Cinematiq – Creator Supreme Edition.** The core platform engine for XV Industries LLC.

## What it does
- **Lite (free):** 720p exports, watermark, ads, creator keeps 100% of their IP.
- **Pro ($500 one-time):** 4K, no ads or watermark, 9:16 face-tracking clips, social automation. The user brings their own API keys (Anthropic, voice/video vendor, S3).
- **Vendor routing:** voice and video jobs go to the approved vendors with the XV affiliate tag.
- **Vendor fee:** works out the 25% fee owed to XV Industries LLC.
- **Merch:** builds zero-inventory listings for Shopify, TikTok Shop and Printify.

## Run the tests
```
python -m pytest
```

## Memory daemon (`xv_cinematiq/memory_daemon.py`)
Chats with Claude and saves the conversation to Supermemory every 2 prompts or 20 seconds.
Set `ANTHROPIC_API_KEY` and `SUPERMEMORY_API_KEY` as environment variables (never in code).

## Production pipeline (`pipeline/production_pipeline.json`)
The 7-step plan: Airtable trigger → Claude script → Cartesia voice → Digen video → S3 vault → Shopify/TikTok merch → Airtable update. It is a design spec to build in Make, not an importable blueprint.
