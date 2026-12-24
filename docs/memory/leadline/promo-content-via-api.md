---
name: promo-content-via-api
description: "Create dev/promo content by API calls as leadline, not by driving the UI; data/images is free to use"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 6a20e644-7c34-4602-8c74-65f0e56258df
  modified: 2026-10-12T16:28:21.461Z
---

Create dev content (locations, events) by posting to the API with curl, using leadline_agent's key as a bearer token (see [[leadline-dev-account]]). Don't drive the UI forms with Playwright for that. Upload images to `/api/v1/users/upload-image` (multipart `metadata` + `file`). Responses come back as CBOR. Locations need `state` along with `city`.

The photos in `data/images` are the navigator's own, free to use for any content. Promo work lives in `tools/promo` (one `<shot>.mjs` per shot over `promo.mjs`, `--fast` / full modes); new shots seed fake data in `web/src/jsPromo` instead of the API.

**Why:** the navigator said the UI path was "probably not the shortest path" (2026-10-12). Using someone else's images in featured promo content is not wanted.
**How to apply:** for fictional promo content, use the API with images from `data/images`.
