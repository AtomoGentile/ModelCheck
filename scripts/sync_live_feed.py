#!/usr/bin/env python3
"""
ModelCheck automated live benchmark feed generator (zero API keys required).

Aggregates verified third-party benchmark results from:
  1. BenchLeader Open Data JSON (https://www.benchleader.com/data/leaderboard.json, CC BY 4.0)
  2. BenchLeader public MCP endpoint (https://www.benchleader.com/mcp, free, read-only)
  3. LiveBench 2.0 official release CSV (auto-discovered from https://livebench.ai/)
  4. OpenRouter public model catalog (https://openrouter.ai/api/v1/models)

Writes `data/live-feed.json`, consumed automatically by the ModelCheck Android app.
"""

from __future__ import annotations

import concurrent.futures
import csv
import datetime as dt
import io
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from typing import Any

USER_AGENT = "ModelCheck-FeedBot/1.3 (+https://github.com/AtomoGentile/ModelCheck)"
BENCHLEADER_JSON_URL = "https://www.benchleader.com/data/leaderboard.json"
BENCHLEADER_MCP_URL = "https://www.benchleader.com/mcp"
OPENROUTER_MODELS_URL = "https://openrouter.ai/api/v1/models"
LIVEBENCH_HOME_URL = "https://livebench.ai/"
LIVEBENCH_FALLBACK_DATE = "20261216"

# Map BenchLeader benchmark IDs -> ModelCheck BenchmarkSource IDs (strict 1:1 scale alignment)
BENCHMARK_ID_MAP = {
    "aa_intelligence_index_v5": "aa_intel",
    "vals_index": "vals_index",
    "vals_science_index": "vals_science",
    "lmarena_text": "lmarena",
    "livebench2_global": "livebench",
    "scale_swe_bench_pro_v2_hard": "swe_pro",
    "aa_terminalbench_41": "terminal_bench",
    "aa_hle_diamond": "hle_diamond",
    "aa_terminalbench_science": "terminal_bench_science",
    "livebench_language": "livebench_language",
}

EFFORT_ORDER = ["none", "minimal", "low", "medium", "high", "xhigh", "max"]
EFFORT_LABELS_IT = {
    "none": "Nessuno",
    "minimal": "Minimo",
    "low": "Basso",
    "medium": "Medio",
    "high": "Alto",
    "xhigh": "Extra-Alto",
    "max": "Max",
}

TRACKED_CREATORS = {
    "Anthropic",
    "OpenAI",
    "Google",
    "DeepSeek",
    "Meta",
    "Mistral AI",
    "Moonshot AI",
    "Alibaba",
    "Z.AI",
    "MiniMax",
    "xAI",
    "Amazon",
    "StepFun",
    "NVIDIA",
    "Xiaomi",
    "Tencent",
    "Thinking Machines",
    "Ant Group",
}

# Always include current-generation core ModelCheck models
MUST_INCLUDE_MODEL_IDS = {
    "claude-opus-5-6",
    "claude-sonnet-5-6",
    "claude-fable-5-2",
    "claude-haiku-5-5",
    "gpt-6-3-astra",
    "gpt-6-2-sol",
    "gpt-6-1-terra",
    "gpt-6-luna",
    "gemini-4-neon",
    "gemini-4-carbon",
    "gemini-helium",
    "gemini-4-hydrogen",
    "gemini-4-argon",
    "gemini-3-8-flash",
    "gemini-3-5-flash-lite",
    "gemma-4-31b",
    "deepseek-v4-1-flash-1214",
    "kimi-k3-2-flash",
    "kimi-k3-1-pro",
    "mistral-5-flash",
    "mistral-5-nano",
    "muse-ember-1-1",
    "muse-glimmer-1-5",
    "minimax-m4",
    "glm-5-3-flash",
    "glm-5-4",
    "qwen4-max",
    "qwen4-35b-a3b",
    "grok-4-7",
    "ergo-1-0",
    "step-5",
}

# Active current-tier models that have no direct successor yet even if older than 150 days
EVERGREEN_CURRENT_TIER_IDS = {
    "gemma-4-31b",
    "gemini-3-5-flash-lite",
    "gemini-3-8-flash",
    "glm-5-3-flash",
}

OVERALL_BENCHMARK_KEYS = {"aa_intel", "vals_index", "lmarena", "livebench"}

LEADING_CREATOR_PREFIXES = (
    "openai ",
    "anthropic ",
    "google ",
    "deepseek ",
    "meta ",
    "mistral ai ",
    "moonshot ai ",
    "alibaba ",
    "amazon ",
    "stepfun ",
    "z ai ",
    "zhipu ",
    "minimax ",
    "nvidia ",
    "xai ",
    "spacexsi ",
    "tencent ",
)

ACCENT_BY_LAB = {
    "google": 0xFF2563EB,
    "openai": 0xFF10B981,
    "anthropic": 0xFFD97706,
    "deepseek": 0xFF6366F1,
    "mistral ai": 0xFFF97316,
    "moonshot ai": 0xFF8B5CF6,
    "alibaba": 0xFF7C3AED,
    "meta": 0xFF06B6D4,
    "xai": 0xFF64748B,
    "z.ai": 0xFF14B8A6,
    "minimax": 0xFFEC4899,
    "amazon": 0xFFF59E0B,
    "stepfun": 0xFF6366F1,
    "nvidia": 0xFF76B900,
}

NON_TEXT_OUT = {"image", "audio", "video"}
CHECKPOINT_REGEX = re.compile(r"(?:-|\s)(?:20\d{2}[-_]?\d{2}[-_]?\d{2}|\d{4})(?:$|[^0-9a-zA-Z])")
CHECKPOINT_TOKEN_REGEX = re.compile(r"(?:^|[^0-9])(20\d{6}|\d{4})(?:$|[^0-9])")

# Automatic detection of non-public / invite-only / verification-gated models from OpenRouter descriptions
RESTRICTED_ACCESS_REGEX = re.compile(
    r"(access is limited|limited access|restricted access|trusted access|"
    r"verified through|verification program|cyber verification|"
    r"invite[- ]only|waitlist|by application|allowlist|whitelist|"
    r"not publicly available|not yet public|private preview|closed beta|"
    r"early access only|authorized security|authorized vulnerability|"
    r"approved defenders|approved organizations|select customers)",
    re.IGNORECASE,
)


def is_restricted_access_description(description: str | None) -> bool:
    if not description:
        return False
    return bool(RESTRICTED_ACCESS_REGEX.search(description))


def is_publicly_available(
    open_weights: bool,
    open_router_match: dict[str, Any] | None,
    p_in: float,
    p_out: float,
) -> tuple[bool, str | None]:
    """
    Returns (True, None) if the model is publicly accessible, or (False, reason) if it
    appears restricted / invite-only / unreleased / benchmark-only.
    """
    if open_router_match is not None:
        desc = open_router_match.get("description") or ""
        if is_restricted_access_description(desc):
            return False, "restricted_access_description"
        return True, None
    # Proprietary model with no public OpenRouter listing and no public API pricing -> not public
    if not open_weights and p_in <= 0.0 and p_out <= 0.0:
        return False, "proprietary_unpriced_unlisted"
    return True, None


MOE_PATTERN = re.compile(r"\b(\d+(?:\.\d+)?)\s*([TB])[-_\s]?A(\d+(?:\.\d+)?)\s*B\b", re.IGNORECASE)
DENSE_ID_PATTERN = re.compile(r"(?:^|[-_\s/])(\d+(?:\.\d+)?)\s*([TB])(?:[-_\s/]|$)", re.IGNORECASE)
DESC_MOE_PATTERN = re.compile(
    r"(\d+(?:\.\d+)?)\s*([TB])\s+(?:total\s+)?(?:parameters?\s+)?(?:and|with|/|,)\s+(\d+(?:\.\d+)?)\s*B\s+active",
    re.IGNORECASE,
)
DESC_DENSE_PATTERN = re.compile(r"\b(\d+(?:\.\d+)?)\s*([TB])\s+(?:dense|open[- ]weight|parameter|model)\b", re.IGNORECASE)


def _to_billions(num_str: str, unit: str) -> float:
    val = float(num_str)
    return round(val * 1000.0 if unit.upper() == "T" else val, 1)


def fetch_hf_total_params_b(hf_id: str | None) -> float | None:
    if not hf_id or "/" not in hf_id:
        return None
    try:
        data = http_get_json(f"https://huggingface.co/api/models/{hf_id.strip()}", timeout=10)
        total = (data.get("safetensors") or {}).get("total")
        if isinstance(total, (int, float)) and total > 100_000_000:
            return round(float(total) / 1e9, 1)
    except Exception:
        pass
    return None


def extract_param_sizes(
    name: str,
    open_router_match: dict[str, Any] | None,
    open_weights: bool,
) -> tuple[float | None, float | None]:
    """
    Returns (total_params_b, active_params_b) automatically extracted from OpenRouter
    hugging_face_id, model name, OpenRouter description, and (for open-weights models)
    the public HuggingFace Hub API (`safetensors.total`).
    """
    hf_id = (open_router_match.get("hugging_face_id") or "").strip() if open_router_match else ""
    desc = (open_router_match.get("description") or "").strip() if open_router_match else ""
    total_b: float | None = None
    active_b: float | None = None

    for source in (hf_id, name):
        if not source:
            continue
        m = MOE_PATTERN.search(source)
        if m:
            total_b = _to_billions(m.group(1), m.group(2))
            active_b = round(float(m.group(3)), 1)
            break

    if total_b is None and desc:
        m = DESC_MOE_PATTERN.search(desc)
        if m:
            total_b = _to_billions(m.group(1), m.group(2))
            active_b = round(float(m.group(3)), 1)

    if total_b is None:
        for source in (hf_id, name):
            if not source:
                continue
            m = DENSE_ID_PATTERN.search(source)
            if m:
                cand = _to_billions(m.group(1), m.group(2))
                if 0.5 <= cand <= 5000.0:
                    total_b = cand
                    break

    if total_b is None and desc:
        m = DESC_DENSE_PATTERN.search(desc)
        if m:
            cand = _to_billions(m.group(1), m.group(2))
            if 0.5 <= cand <= 5000.0:
                total_b = cand

    if total_b is None and open_weights and hf_id:
        total_b = fetch_hf_total_params_b(hf_id)

    return total_b, active_b


def http_get_text(url: str, timeout: int = 20, headers: dict[str, str] | None = None) -> str:
    hdrs = {"User-Agent": USER_AGENT}
    if headers:
        hdrs.update(headers)
    req = urllib.request.Request(url, headers=hdrs)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read().decode("utf-8", errors="replace")


def http_get_json(url: str, timeout: int = 20) -> Any:
    return json.loads(http_get_text(url, timeout=timeout, headers={"Accept": "application/json"}))


def mcp_call(tool_name: str, arguments: dict[str, Any], retries: int = 2) -> dict[str, Any]:
    payload = json.dumps(
        {
            "jsonrpc": "2.0",
            "id": 1,
            "method": "tools/call",
            "params": {"name": tool_name, "arguments": arguments},
        }
    ).encode("utf-8")
    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json, text/event-stream",
        "User-Agent": USER_AGENT,
    }
    last_err: Exception | None = None
    for attempt in range(retries + 1):
        try:
            req = urllib.request.Request(BENCHLEADER_MCP_URL, data=payload, headers=headers)
            with urllib.request.urlopen(req, timeout=25) as resp:
                raw = json.loads(resp.read().decode("utf-8"))
            text = raw["result"]["content"][0]["text"]
            return json.loads(text)
        except Exception as err:
            last_err = err
            if attempt < retries:
                time.sleep(0.8 * (attempt + 1))
    raise RuntimeError(f"MCP call {tool_name}({arguments}) failed: {last_err}")


def canonical_lab_name(raw: str | None) -> str:
    s = (raw or "").strip().lower()
    mapping = {
        "openai": "OpenAI",
        "anthropic": "Anthropic",
        "google": "Google",
        "deepseek": "DeepSeek",
        "x-ai": "xAI",
        "xai": "xAI",
        "spacexai": "xAI",
        "spacexsi": "xAI",
        "meta": "Meta",
        "meta-llama": "Meta",
        "mistralai": "Mistral AI",
        "mistral": "Mistral AI",
        "mistral ai": "Mistral AI",
        "moonshotai": "Moonshot AI",
        "moonshot": "Moonshot AI",
        "moonshot ai": "Moonshot AI",
        "qwen": "Alibaba",
        "alibaba": "Alibaba",
        "z-ai": "Z.AI",
        "z.ai": "Z.AI",
        "zhipu": "Z.AI",
        "zhipu ai": "Z.AI",
        "minimax": "MiniMax",
        "nvidia": "NVIDIA",
        "amazon": "Amazon",
        "tencent": "Tencent",
        "stepfun": "StepFun",
    }
    return mapping.get(s, (raw or "AI Lab").strip() or "AI Lab")


def normalize_key(raw: str) -> str:
    return re.sub(r"[^a-z0-9]+", " ", raw.lower()).strip()


def canonical_match_key(raw: str) -> str:
    cleaned = raw.split(": ", 1)[1] if ": " in raw else raw
    norm = normalize_key(cleaned)
    for prefix in LEADING_CREATOR_PREFIXES:
        if norm.startswith(prefix) and len(norm) > len(prefix) + 1:
            norm = norm[len(prefix) :].strip()
            break
    norm = re.sub(r"\s+1\s+0$", "", norm).strip()
    return norm


def has_conflicting_checkpoint(a: str, b: str) -> bool:
    ta = set(CHECKPOINT_TOKEN_REGEX.findall(a))
    tb = set(CHECKPOINT_TOKEN_REGEX.findall(b))
    return ta != tb and (bool(ta) or bool(tb))


def canonical_effort(raw: str | None) -> str | None:
    if not raw:
        return None
    s = raw.lower().split(",", 1)[0].strip().replace("_", "-")
    mapping = {
        "none": "none",
        "no-reasoning": "none",
        "non-reasoning": "none",
        "off": "none",
        "minimal": "minimal",
        "min": "minimal",
        "low": "low",
        "medium": "medium",
        "med": "medium",
        "high": "high",
        "thinking": "thinking",
        "xhigh": "xhigh",
        "extra-high": "xhigh",
        "max": "max",
    }
    return mapping.get(s)


def format_release_date_it(iso_date: str | None) -> str:
    if not iso_date:
        return "Live"
    months_it = [
        "",
        "Gen",
        "Feb",
        "Mar",
        "Apr",
        "Mag",
        "Giu",
        "Lug",
        "Ago",
        "Set",
        "Ott",
        "Nov",
        "Dic",
    ]
    try:
        parsed = dt.date.fromisoformat(iso_date[:10])
        return f"{parsed.day} {months_it[parsed.month]} {parsed.year}"
    except ValueError:
        return iso_date


def fetch_livebench_csv() -> tuple[str | None, dict[str, dict[str, float]]]:
    """Auto-discovers latest LiveBench 2.0 release date and parses coding/reasoning/global scores."""
    latest_date = LIVEBENCH_FALLBACK_DATE
    try:
        html = http_get_text(LIVEBENCH_HOME_URL, timeout=15)
        m = re.search(r'src="\.?(/static/js/main\.[^"]+\.js)"', html)
        if m:
            js_url = f"https://livebench.ai{m.group(1)}"
            js = http_get_text(js_url, timeout=15)
            dates = sorted(set(re.findall(r"202[6-9][01]\d[0-3]\d", js)))
            if dates:
                latest_date = dates[-1]
    except Exception as err:
        print(f"[warn] LiveBench date discovery fallback ({LIVEBENCH_FALLBACK_DATE}): {err}", file=sys.stderr)

    scores_by_norm: dict[str, dict[str, float]] = {}
    try:
        csv_text = http_get_text(f"https://livebench.ai/data/{latest_date}/table.csv", timeout=15)
        reader = csv.DictReader(io.StringIO(csv_text))
        for row in reader:
            raw_model = (row.get("model") or "").strip()
            if not raw_model:
                continue
            numeric_vals: list[float] = []
            entry: dict[str, float] = {}
            for col, val in row.items():
                if col == "model" or val is None or not val.strip():
                    continue
                try:
                    num = float(val.strip())
                except ValueError:
                    continue
                if num <= 0:
                    continue
                numeric_vals.append(num)
                col_l = col.strip().lower()
                if col_l == "coding":
                    entry["livebench_coding"] = round(num, 2)
                elif col_l == "reasoning":
                    entry["livebench_reasoning"] = round(num, 2)
            if numeric_vals:
                entry["livebench"] = round(sum(numeric_vals) / len(numeric_vals), 2)
            if entry:
                scores_by_norm[normalize_key(raw_model)] = entry
        return latest_date, scores_by_norm
    except Exception as err:
        print(f"[warn] LiveBench CSV fetch failed: {err}", file=sys.stderr)
        return None, {}


def fetch_openrouter_index() -> tuple[dict[str, dict[str, Any]], dict[str, dict[str, Any]], dict[str, dict[str, Any]]]:
    by_id: dict[str, dict[str, Any]] = {}
    by_norm: dict[str, dict[str, Any]] = {}
    by_canon: dict[str, dict[str, Any]] = {}
    try:
        data = http_get_json(OPENROUTER_MODELS_URL, timeout=25).get("data", [])
        for item in data:
            mid = (item.get("id") or "").lower().strip()
            if not mid or mid.startswith("~") or ":" in mid:
                continue
            arch = item.get("architecture") or {}
            if (arch.get("tokenizer") or "").lower() == "router":
                continue
            out_mods = [m.lower() for m in (arch.get("output_modalities") or [])]
            if out_mods and ("text" not in out_mods or any(m in NON_TEXT_OUT for m in out_mods)):
                continue
            by_id[mid] = item
            raw_name = item.get("name") or mid
            clean_name = raw_name.split(": ", 1)[1].strip() if ": " in raw_name else raw_name
            by_norm.setdefault(normalize_key(clean_name), item)
            by_canon.setdefault(canonical_match_key(clean_name), item)
    except Exception as err:
        print(f"[warn] OpenRouter fetch failed: {err}", file=sys.stderr)
    return by_id, by_norm, by_canon


def build_live_feed() -> dict[str, Any]:
    now_utc = dt.datetime.now(dt.timezone.utc)
    cutoff_90d = (now_utc - dt.timedelta(days=90)).date()

    # 1. Fetch OpenRouter clean text LLMs first so we can guarantee enrichment of ALL recent OpenRouter launches!
    or_by_id, or_by_norm, or_by_canon = fetch_openrouter_index()
    print(f"[info] OpenRouter clean text LLMs indexed: {len(or_by_id)}")

    recent_30d_epoch = int((now_utc - dt.timedelta(days=30)).timestamp())
    recent_or_norms: set[str] = set()
    recent_or_canons: set[str] = set()
    restricted_or_norms: set[str] = set()
    restricted_or_canons: set[str] = set()
    for item in or_by_id.values():
        raw_name = item.get("name") or item.get("id") or ""
        clean_name = raw_name.split(": ", 1)[1].strip() if ": " in raw_name else raw_name
        if is_restricted_access_description(item.get("description")):
            restricted_or_norms.add(normalize_key(clean_name))
            restricted_or_canons.add(canonical_match_key(clean_name))
            continue
        created = item.get("created")
        if isinstance(created, (int, float)) and created >= recent_30d_epoch:
            recent_or_norms.add(normalize_key(clean_name))
            recent_or_canons.add(canonical_match_key(clean_name))

    # 2. Fetch BenchLeader Open Data JSON (top 100 configs)
    bl_open = http_get_json(BENCHLEADER_JSON_URL, timeout=25)
    as_of = bl_open.get("as_of") or now_utc.date().isoformat()
    open_rows = bl_open.get("rows", [])
    print(f"[info] BenchLeader Open Data: as_of={as_of}, {len(open_rows)} rows")

    # 3. Fetch BenchLeader MCP ranked models (up to 300 models to cover smaller/budget new releases too)
    lb_rows: list[dict[str, Any]] = []
    for offset in (0, 100, 200):
        page = mcp_call("get_leaderboard", {"limit": 100, "offset": offset})
        rows_chunk = page.get("rows", [])
        lb_rows.extend(rows_chunk)
        if len(rows_chunk) < 100:
            break
    print(f"[info] BenchLeader MCP leaderboard: {len(lb_rows)} models fetched")

    # Priority selection for full get_model enrichment:
    # P1: MUST_INCLUDE_MODEL_IDS (core dataset models; still gated by automatic public-availability check)
    # P2: Any model matching a recent (30d) public OpenRouter text LLM launch
    # P3: Top 45 overall public models
    # P4: Tracked-creator public models in top 120
    selected_ids: list[str] = []
    seen_ids: set[str] = set()
    recent_matched_ids: set[str] = set()

    def add_selected(mid_val: str) -> None:
        m = mid_val.strip().lower()
        if m and m not in seen_ids:
            seen_ids.add(m)
            selected_ids.append(m)

    def is_row_obviously_non_public(row: dict[str, Any]) -> bool:
        mname = (row.get("model") or "").strip()
        n_key = normalize_key(mname)
        c_key = canonical_match_key(mname)
        if n_key in restricted_or_norms or c_key in restricted_or_canons:
            return True
        if not row.get("open_weights") and row.get("blended_usd_per_1m_tokens") is None:
            if n_key not in or_by_norm and c_key not in or_by_canon:
                return True
        return False

    for mid in sorted(MUST_INCLUDE_MODEL_IDS):
        add_selected(mid)

    for row in lb_rows:
        mid = (row.get("model_id") or "").strip().lower()
        mname = (row.get("model") or "").strip()
        if not mid or not mname or is_row_obviously_non_public(row):
            continue
        if normalize_key(mname) in recent_or_norms or canonical_match_key(mname) in recent_or_canons:
            recent_matched_ids.add(mid)
            add_selected(mid)

    for row in lb_rows:
        mid = (row.get("model_id") or "").strip().lower()
        rank = row.get("rank") or 999
        if mid and rank <= 45 and not is_row_obviously_non_public(row):
            add_selected(mid)

    for row in lb_rows:
        mid = (row.get("model_id") or "").strip().lower()
        creator = canonical_lab_name(row.get("developer"))
        rank = row.get("rank") or 999
        if mid and creator in TRACKED_CREATORS and rank <= 120 and not is_row_obviously_non_public(row):
            add_selected(mid)

    # P5: Broad public open-weights coverage across all size classes (up to rank 180)
    open_weight_ids: set[str] = set()
    for row in lb_rows:
        mid = (row.get("model_id") or "").strip().lower()
        rank = row.get("rank") or 999
        if mid and row.get("open_weights") and rank <= 180 and not is_row_obviously_non_public(row):
            open_weight_ids.add(mid)
            add_selected(mid)

    selected_ids = selected_ids[:140]
    print(f"[info] Enriching {len(selected_ids)} models ({len(recent_matched_ids)} recent OpenRouter matches) via BenchLeader MCP + 10 official benchmarks...")

    # 3. Fetch top-25 boards for each of the 10 official ModelCheck benchmarks (catches peak scores across all efforts!)
    board_scores: dict[str, dict[str, float]] = {}  # norm_model_name -> {mc_bench_id: max_val}
    aa_v5_by_config: dict[str, float] = {}  # configuration_id (e.g. "gpt-6-3-astra@max") -> aa_v5
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        futs = {
            pool.submit(mcp_call, "get_benchmark", {"benchmark": bl_bid, "limit": 25}): mc_bid
            for bl_bid, mc_bid in BENCHMARK_ID_MAP.items()
        }
        for fut, mc_bid in futs.items():
            try:
                res = fut.result()
                for entry in res.get("top", []):
                    mname = (entry.get("model") or "").strip()
                    val = entry.get("value")
                    if not mname or not isinstance(val, (int, float)) or val <= 0:
                        continue
                    key = normalize_key(mname)
                    prev = board_scores.setdefault(key, {}).get(mc_bid)
                    if prev is None or float(val) > prev:
                        board_scores[key][mc_bid] = round(float(val), 2)
                    if mc_bid == "aa_intel":
                        cid = (entry.get("configuration_id") or "").strip().lower()
                        if cid:
                            aa_v5_by_config[cid] = round(float(val), 2)
            except Exception as err:
                print(f"[warn] get_benchmark {mc_bid} failed: {err}", file=sys.stderr)

    # 4. Fetch full model profiles via get_model
    profiles: dict[str, dict[str, Any]] = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        futs = {
            pool.submit(mcp_call, "get_model", {"model": mid, "results_limit": 50}): mid
            for mid in selected_ids
        }
        for fut, mid in futs.items():
            try:
                prof = fut.result()
                if prof and prof.get("model"):
                    profiles[mid] = prof
            except Exception as err:
                print(f"[warn] get_model({mid}) skipped: {err}", file=sys.stderr)

    print(f"[info] Retrieved {len(profiles)} full model profiles from BenchLeader MCP")

    # 5. Fetch LiveBench 2.0 CSV
    lb2_date, lb2_scores = fetch_livebench_csv()
    print(f"[info] LiveBench 2.0 ({lb2_date}): {len(lb2_scores)} models")

    # Group BenchLeader open-data rows by base model ID for extra effort coverage
    open_by_id: dict[str, list[dict[str, Any]]] = {}
    for row in open_rows:
        cid = (row.get("configuration_id") or "").lower()
        base_id = cid.split("@", 1)[0]
        if base_id:
            open_by_id.setdefault(base_id, []).append(row)

    models_out: list[dict[str, Any]] = []
    for mid in selected_ids:
        prof = profiles.get(mid)
        if not prof:
            continue

        cfg = prof.get("configuration") or {}
        name = (prof.get("model") or cfg.get("model") or "").strip()
        if not name:
            continue
        creator = canonical_lab_name(prof.get("developer") or cfg.get("developer"))
        rank = prof.get("rank") or cfg.get("rank") or 999
        release_iso = cfg.get("release_date")
        # Keep models in MUST_INCLUDE, recent OpenRouter launches, top 45, open-weights (P5), or released within last 90 days
        if mid not in MUST_INCLUDE_MODEL_IDS and mid not in recent_matched_ids and mid not in open_weight_ids and rank > 45:
            if release_iso:
                try:
                    if dt.date.fromisoformat(release_iso[:10]) < cutoff_90d:
                        continue
                except ValueError:
                    pass

        norm_name = normalize_key(name)
        canon_name = canonical_match_key(name)

        # Aggregate scores across: BenchLeader index + profile results + benchmark top-25 boards + LiveBench 2.0 CSV
        scores: dict[str, float] = {}
        bl_index = cfg.get("index")
        if isinstance(bl_index, (int, float)) and bl_index > 0:
            scores["benchleader"] = round(float(bl_index), 2)

        for res in prof.get("results", []):
            mc_bid = BENCHMARK_ID_MAP.get(res.get("benchmark_id") or "")
            val = res.get("value")
            if mc_bid and isinstance(val, (int, float)) and val > 0:
                prev = scores.get(mc_bid)
                if prev is None or float(val) > prev:
                    scores[mc_bid] = round(float(val), 2)

        for mc_bid, val in board_scores.get(norm_name, {}).items():
            prev = scores.get(mc_bid)
            if prev is None or val > prev:
                scores[mc_bid] = val

        lb2_entry = lb2_scores.get(norm_name)
        if lb2_entry:
            for k, v in lb2_entry.items():
                scores[k] = v

        # Reasoning effort profiles from primary configuration + other_configurations + open_rows
        efforts_map: dict[str, float] = {}
        for c_item in [cfg, *(prof.get("other_configurations") or [])]:
            eff = canonical_effort(c_item.get("effort"))
            idx = c_item.get("index")
            if eff and isinstance(idx, (int, float)) and idx > 0:
                prev = efforts_map.get(eff)
                if prev is None or float(idx) > prev:
                    efforts_map[eff] = round(float(idx), 2)
        for o_row in open_by_id.get(mid, []):
            eff = canonical_effort(o_row.get("effort"))
            idx = o_row.get("index")
            if eff and isinstance(idx, (int, float)) and idx > 0:
                prev = efforts_map.get(eff)
                if prev is None or float(idx) > prev:
                    efforts_map[eff] = round(float(idx), 2)

        peak_effort_bl = max(efforts_map.values()) if efforts_map else None
        if peak_effort_bl and (scores.get("benchleader") is None or peak_effort_bl > scores["benchleader"]):
            scores["benchleader"] = peak_effort_bl

        reasoning_levels: list[dict[str, Any]] = []
        for eff_key in sorted(
            efforts_map.keys(),
            key=lambda k: EFFORT_ORDER.index(k) if k in EFFORT_ORDER else len(EFFORT_ORDER),
        ):
            idx_val = efforts_map[eff_key]
            reasoning_levels.append(
                {
                    "level": eff_key,
                    "labelIt": EFFORT_LABELS_IT.get(eff_key, eff_key.title()),
                    "isDefault": eff_key == canonical_effort(cfg.get("effort")),
                    "isBest": idx_val == peak_effort_bl,
                    "benchLeaderIndex": idx_val,
                }
            )

        # Match OpenRouter entry for live pricing / context / max_output / openRouterId
        or_match = or_by_norm.get(norm_name)
        if or_match is None:
            cand = or_by_canon.get(canon_name)
            if cand is not None and not has_conflicting_checkpoint(name, cand.get("name") or ""):
                or_match = cand
        if or_match is None:
            for or_id, item in or_by_id.items():
                tail = or_id.split("/", 1)[-1].replace(".", "-")
                if tail == mid:
                    or_match = item
                    break

        price_obj = cfg.get("price") or {}
        p_in = price_obj.get("input_usd_per_mtok") or price_obj.get("input_usd_per_1m_tokens")
        p_out = price_obj.get("output_usd_per_mtok") or price_obj.get("output_usd_per_1m_tokens")
        ctx = cfg.get("context_window_tokens") or 200_000
        max_out = 32_000
        multimodal = True
        open_router_id: str | None = None

        if or_match is not None:
            open_router_id = (or_match.get("id") or "").lower()
            or_pricing = or_match.get("pricing") or {}
            try:
                or_in = float(or_pricing.get("prompt")) * 1_000_000.0
                or_out = float(or_pricing.get("completion")) * 1_000_000.0
                if or_in >= 0 and or_out >= 0 and (or_in > 0 or or_out > 0):
                    if p_in is None or p_out is None:
                        p_in, p_out = round(or_in, 4), round(or_out, 4)
            except (TypeError, ValueError):
                pass
            or_ctx = or_match.get("context_length")
            if isinstance(or_ctx, int) and or_ctx > 0:
                ctx = max(int(ctx), or_ctx)
            or_max_out = (or_match.get("top_provider") or {}).get("max_completion_tokens")
            if isinstance(or_max_out, int) and or_max_out > 0:
                max_out = or_max_out
            in_mods = [m.lower() for m in ((or_match.get("architecture") or {}).get("input_modalities") or [])]
            if in_mods:
                multimodal = any(m in {"image", "video", "audio"} for m in in_mods)

        p_in_val = round(float(p_in), 4) if isinstance(p_in, (int, float)) and p_in >= 0 else 0.0
        p_out_val = round(float(p_out), 4) if isinstance(p_out, (int, float)) and p_out >= 0 else 0.0
        tps_val = round(float(cfg.get("output_tokens_per_second") or 0.0), 1)
        ttft_val = round(float(cfg.get("time_to_first_token_seconds") or 0.0), 2)
        open_weights = bool(cfg.get("open_weights", False))

        is_pub, skip_reason = is_publicly_available(
            open_weights=open_weights,
            open_router_match=or_match,
            p_in=p_in_val,
            p_out=p_out_val,
        )
        if not is_pub:
            print(f"[skip] Non-public model excluded: {name} ({mid}) [{skip_reason}]")
            continue
        reasoning_cap = bool(prof.get("reasoning", True) or reasoning_levels)
        is_ckpt = bool(CHECKPOINT_REGEX.search(mid) or CHECKPOINT_REGEX.search(name) or "preview" in mid)

        name_l = name.lower()
        if any(k in name_l for k in ("flash-lite", "lite", "nano", "luna")):
            tier = "Flash-Lite"
        elif any(k in name_l for k in ("flash", "mini", "haiku", "ember", "helium", "hydrogen", "glimmer")):
            tier = "Flash"
        elif open_weights:
            tier = "Open"
        else:
            tier = "Frontier"

        providers = [
            {
                "providerName": f"{creator} API",
                "inputPricePer1M": p_in_val,
                "outputPricePer1M": p_out_val,
                "outputTokensPerSec": tps_val,
                "ttftSeconds": ttft_val,
                "isOfficial": True,
                "badge": "Ufficiale",
            }
        ]
        if open_router_id:
            providers.append(
                {
                    "providerName": "OpenRouter",
                    "inputPricePer1M": p_in_val,
                    "outputPricePer1M": p_out_val,
                    "outputTokensPerSec": tps_val,
                    "ttftSeconds": ttft_val,
                    "isOfficial": False,
                    "badge": "Live",
                }
            )

        bl_score = scores.get("benchleader")
        aa_score = scores.get("aa_intel")
        best_for = (
            f"AA v5.1: {aa_score:.1f} · BL: {bl_score:.1f}"
            if aa_score and bl_score
            else f"BenchLeader {bl_score:.1f}"
            if bl_score
            else "Live Benchmark"
        )
        strengths: list[str] = []
        if bl_score:
            strengths.append(f"BenchLeader Index v1.9: {bl_score:.1f} (aggiornato al {as_of})")
        if aa_score:
            strengths.append(f"AA Intelligence Index v5.1: {aa_score:.1f}")
        if "vals_index" in scores:
            strengths.append(f"Vals Index: {scores['vals_index']:.2f}%")
        if "livebench" in scores:
            strengths.append(f"LiveBench 2.0: {scores['livebench']:.1f}")
        if "lmarena" in scores:
            strengths.append(f"LMArena Text Elo: {scores['lmarena']:.0f}")
        if not strengths:
            strengths.append(f"Sincronizzato automaticamente il {as_of}")

        caveats: list[str] = []
        if len(scores) < 3:
            caveats.append("Copertura parziale sui singoli benchmark: altri test compariranno automaticamente appena pubblicati")

        total_params_b, active_params_b = extract_param_sizes(
            name=name,
            open_router_match=or_match,
            open_weights=open_weights,
        )

        models_out.append(
            {
                "id": mid,
                "name": name,
                "creator": creator,
                "family": creator,
                "releaseDate": format_release_date_it(release_iso),
                "_release_iso": release_iso or "",
                "openWeights": open_weights,
                "reasoningCapable": reasoning_cap,
                "multimodal": multimodal,
                "contextWindowTokens": int(ctx),
                "maxOutputTokens": int(max_out),
                "inputPricePer1M": p_in_val,
                "outputPricePer1M": p_out_val,
                "outputTokensPerSec": tps_val,
                "ttftSeconds": ttft_val,
                "scores": scores,
                "providers": providers,
                "bestForTag": best_for,
                "taglineIt": f"Sincronizzato automaticamente da valutatori indipendenti (BenchLeader CC BY 4.0, LiveBench 2.0, OpenRouter) al {as_of}.",
                "strengthsIt": strengths[:4],
                "caveatsIt": caveats,
                "openRouterId": open_router_id,
                "aaSlug": mid,
                "accentHex": ACCENT_BY_LAB.get(creator.lower(), 0xFF4F46E5),
                "tier": tier,
                "reasoningLevels": reasoning_levels,
                "statusNoteIt": f"Feed automatico · {len(scores)} benchmark ({as_of})",
                "isAutoDiscovered": False,
                "isCheckpoint": is_ckpt,
                "totalParamsB": total_params_b,
                "activeParamsB": active_params_b,
            }
        )

    models_out = prune_obsolete_and_duplicate_models(models_out, now_utc.date())
    enrich_effort_aa_scores(models_out, profiles, aa_v5_by_config)
    models_out.sort(key=lambda m: (m["scores"].get("benchleader") or 0.0), reverse=True)
    return {
        "schema_version": 1,
        "as_of": as_of,
        "generated_at": now_utc.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "livebench_release": lb2_date,
        "attribution": "BenchLeader Index & category scores: CC BY 4.0 (https://www.benchleader.com); LiveBench 2.0 (https://livebench.ai); OpenRouter (https://openrouter.ai).",
        "model_count": len(models_out),
        "models": models_out,
    }


def enrich_effort_aa_scores(
    models: list[dict[str, Any]],
    profiles: dict[str, dict[str, Any]],
    aa_v5_by_config: dict[str, float],
) -> None:
    """
    For every active model with >= 2 reasoning effort configurations, fetches per-effort
    AA Intelligence Index v5.1 scores via BenchLeader MCP `get_model(model, effort=...)`.
    AA v5.1 evaluates every effort level on the exact same 9-benchmark suite, eliminating
    partial-coverage BenchLeader inversions (e.g. `max` scoring lower than `low`/`xhigh`).
    """
    tasks: list[tuple[dict[str, Any], str]] = []
    effort_candidates_by_id: dict[str, set[str]] = {}

    for m in models:
        mid = m["id"]
        prof = profiles.get(mid)
        if not prof:
            continue
        efforts: set[str] = set()
        cfg = prof.get("configuration") or {}
        e0 = canonical_effort(cfg.get("effort"))
        if e0:
            efforts.add(e0)
        for oc in prof.get("other_configurations") or []:
            ek = canonical_effort(oc.get("effort"))
            if ek:
                efforts.add(ek)
        if len(efforts) >= 2:
            effort_candidates_by_id[mid] = efforts
            for ek in sorted(efforts, key=lambda k: EFFORT_ORDER.index(k) if k in EFFORT_ORDER else len(EFFORT_ORDER)):
                tasks.append((m, ek))

    if not tasks:
        return

    print(f"[info] Enriching per-effort AA v5.1 across {len(effort_candidates_by_id)} multi-effort models ({len(tasks)} effort configs)...")

    per_model_results: dict[str, dict[str, dict[str, Any]]] = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        futs = {
            pool.submit(mcp_call, "get_model", {"model": m["id"], "effort": eff, "results_limit": 50}): (m["id"], eff)
            for m, eff in tasks
        }
        for fut, (mid, eff) in futs.items():
            try:
                per_model_results.setdefault(mid, {})[eff] = fut.result()
            except Exception as err:
                print(f"[warn] get_model({mid}, effort={eff}) skipped: {err}", file=sys.stderr)

    for m in models:
        mid = m["id"]
        eff_data = per_model_results.get(mid)
        if not eff_data:
            continue

        scores = m["scores"]
        existing_levels = {lvl["level"]: dict(lvl) for lvl in (m.get("reasoningLevels") or [])}

        for eff, gm in eff_data.items():
            cfg = gm.get("configuration") or {}
            bl_idx = cfg.get("index")
            aa_v5: float | None = aa_v5_by_config.get(f"{mid}@{eff}")
            for res in gm.get("results") or []:
                bid = res.get("benchmark_id") or ""
                val = res.get("value")
                if not isinstance(val, (int, float)) or val <= 0:
                    continue
                if bid == "aa_intelligence_index_v5":
                    aa_v5 = round(float(val), 2)
                mc_bid = BENCHMARK_ID_MAP.get(bid)
                if mc_bid:
                    prev = scores.get(mc_bid)
                    if prev is None or float(val) > prev:
                        scores[mc_bid] = round(float(val), 2)

            if aa_v5 is None and not (isinstance(bl_idx, (int, float)) and bl_idx > 0):
                continue

            entry = existing_levels.get(eff) or {
                "level": eff,
                "labelIt": EFFORT_LABELS_IT.get(eff, eff.title()),
                "isDefault": False,
                "isBest": False,
            }
            if aa_v5 is not None:
                entry["aaIndexV51"] = aa_v5
            if isinstance(bl_idx, (int, float)) and bl_idx > 0:
                entry["benchLeaderIndex"] = round(float(bl_idx), 2)
            existing_levels[eff] = entry

        if not existing_levels:
            continue

        aa_vals = [v["aaIndexV51"] for v in existing_levels.values() if isinstance(v.get("aaIndexV51"), (int, float))]
        use_aa_peak = len(aa_vals) >= 2
        peak_aa = max(aa_vals) if aa_vals else None
        bl_vals = [v["benchLeaderIndex"] for v in existing_levels.values() if isinstance(v.get("benchLeaderIndex"), (int, float))]
        peak_bl = max(bl_vals) if bl_vals else None

        rebuilt: list[dict[str, Any]] = []
        for eff_key in sorted(
            existing_levels.keys(),
            key=lambda k: EFFORT_ORDER.index(k) if k in EFFORT_ORDER else len(EFFORT_ORDER),
        ):
            lvl = existing_levels[eff_key]
            if use_aa_peak and peak_aa is not None:
                lvl["isBest"] = lvl.get("aaIndexV51") == peak_aa
            elif peak_bl is not None:
                lvl["isBest"] = lvl.get("benchLeaderIndex") == peak_bl
            rebuilt.append(lvl)

        m["reasoningLevels"] = rebuilt


def _lineage_and_version(name: str) -> tuple[str, tuple[int, ...]] | None:
    """
    Extracts (family_lineage, comparable_version_tuple) for automatic generational pruning so
    older minor/major releases of the exact same model line are retired automatically.
    """
    n = normalize_key(name)

    # Anthropic lines: Claude Opus / Sonnet / Fable / Haiku
    m = re.match(r"^claude (opus|sonnet|fable|haiku) (\d+)(?: (\d+))?$", n)
    if m:
        return (f"claude-{m.group(1)}", (int(m.group(2)), int(m.group(3) or 0)))

    # OpenAI GPT lines: GPT-6.3 Astra, GPT-6.2 Sol, GPT-6.1 Terra, GPT-6 Luna
    m = re.match(r"^gpt (\d+)(?: (\d+))? (astra|sol|terra|luna)$", n)
    if m:
        return (f"gpt-{m.group(3)}", (int(m.group(1)), int(m.group(2) or 0)))

    # OpenAI legacy GPT-5.x (Pro, Codex, base) -> superseded once GPT-6 exists
    m = re.match(r"^gpt 5(?:\b| .*)", n)
    if m:
        return ("gpt-legacy-5", (5, 0))

    # Google Gemini Flash-Lite vs Flash vs Pro
    m = re.match(r"^gemini (\d+)(?: (\d+))? flash lite$", n)
    if m:
        return ("gemini-flash-lite", (int(m.group(1)), int(m.group(2) or 0)))
    m = re.match(r"^gemini (\d+)(?: (\d+))? flash$", n)
    if m:
        return ("gemini-flash", (int(m.group(1)), int(m.group(2) or 0)))
    m = re.match(r"^gemini (\d+)(?: (\d+))? pro$", n)
    if m:
        return ("gemini-pro", (int(m.group(1)), int(m.group(2) or 0)))

    # DeepSeek V4.1 Flash checkpoints: keep latest MMDD checkpoint (and drop undated alias)
    m = re.match(r"^deepseek v(\d+)(?: (\d+))? flash(?: (\d{4}))?$", n)
    if m:
        ckpt = int(m.group(3)) if m.group(3) else 0
        return (f"deepseek-v{m.group(1)}-flash", (int(m.group(1)), int(m.group(2) or 0), ckpt))

    # Meta Muse lines
    m = re.match(r"^muse ember(?: (\d+)(?: (\d+))?)?$", n)
    if m:
        return ("muse-ember", (int(m.group(1) or 1), int(m.group(2) or 0)))
    m = re.match(r"^muse glimmer(?: (\d+)(?: (\d+))?)?$", n)
    if m:
        return ("muse-glimmer", (int(m.group(1) or 1), int(m.group(2) or 0)))
    if n.startswith("muse spark"):
        return ("muse-spark-legacy", (1, 0))
    if n == "muse wonder":
        return ("muse-wonder", (1, 0))
    if n == "muse wonder full":
        return ("muse-wonder", (2, 0))

    # Alibaba Qwen Max line (Qwen3.8 Max -> Qwen4 Max)
    m = re.match(r"^qwen ?(\d+)(?: (\d+))? max$", n)
    if m:
        return ("qwen-max", (int(m.group(1)), int(m.group(2) or 0)))

    # Moonshot Kimi Pro vs Flash
    m = re.match(r"^kimi k(\d+)(?: (\d+))?(?: pro)?$", n)
    if m:
        return ("kimi-pro", (int(m.group(1)), int(m.group(2) or 0)))
    m = re.match(r"^kimi k(\d+)(?: (\d+))? flash$", n)
    if m:
        return ("kimi-flash", (int(m.group(1)), int(m.group(2) or 0)))

    # Grok line
    m = re.match(r"^grok (\d+)(?: (\d+))?$", n)
    if m:
        return ("grok", (int(m.group(1)), int(m.group(2) or 0)))

    # Mistral Large 4 (legacy)
    if n == "mistral large 4":
        return ("mistral-legacy-4", (4, 0))

    return None


def prune_obsolete_and_duplicate_models(models: list[dict[str, Any]], today: dt.date) -> list[dict[str, Any]]:
    # 1. Deduplicate by normalized name (keep richer score set)
    deduped: dict[str, dict[str, Any]] = {}
    for m in models:
        key = normalize_key(m["name"])
        prev = deduped.get(key)
        if prev is None or len(m["scores"]) > len(prev["scores"]):
            deduped[key] = m
    candidates = list(deduped.values())

    # 2. Compute highest version per lineage
    best_ver_by_lineage: dict[str, tuple[int, ...]] = {}
    has_gpt6 = any(normalize_key(m["name"]).startswith("gpt 6") for m in candidates)
    has_gemini4 = any(normalize_key(m["name"]).startswith("gemini 4") for m in candidates)
    has_mistral5 = any(normalize_key(m["name"]).startswith("mistral 5") for m in candidates)
    has_muse_next = any(normalize_key(m["name"]).startswith(("muse wonder", "muse ember", "muse glimmer")) for m in candidates)

    for m in candidates:
        lv = _lineage_and_version(m["name"])
        if lv is not None:
            lin, ver = lv
            if lin not in best_ver_by_lineage or ver > best_ver_by_lineage[lin]:
                best_ver_by_lineage[lin] = ver

    cutoff_150d = today - dt.timedelta(days=150)
    cutoff_240d = today - dt.timedelta(days=240)
    cutoff_21d = today - dt.timedelta(days=21)
    kept: list[dict[str, Any]] = []

    for m in candidates:
        mid = m["id"]
        rel_iso = m.pop("_release_iso", "")
        rel_date: dt.date | None = None
        if rel_iso:
            try:
                rel_date = dt.date.fromisoformat(rel_iso[:10])
            except ValueError:
                rel_date = None

        lv = _lineage_and_version(m["name"])
        if lv is not None:
            lin, ver = lv
            if lin == "gpt-legacy-5" and has_gpt6:
                continue
            if lin == "gemini-pro" and ver < (4, 0) and has_gemini4:
                continue
            if lin == "mistral-legacy-4" and has_mistral5:
                continue
            if lin == "muse-spark-legacy" and has_muse_next:
                continue
            if ver < best_ver_by_lineage.get(lin, ver):
                continue

        # Age cutoff: 150 days for closed models, 240 days for open-weights (local models stay relevant longer)
        age_cutoff = cutoff_240d if m.get("openWeights") else cutoff_150d
        if rel_date is not None and rel_date < age_cutoff and mid not in EVERGREEN_CURRENT_TIER_IDS:
            continue

        # Minimum benchmark evidence: require at least 1 active OVERALL benchmark (or >= 2 total scores)
        # unless brand-new (< 21 days) or an active evergreen tier (e.g. Gemini 3.5 Flash-Lite)
        scores = m.get("scores") or {}
        overall_hits = sum(1 for k in OVERALL_BENCHMARK_KEYS if k in scores)
        is_brand_new = rel_date is not None and rel_date >= cutoff_21d
        if overall_hits == 0 and mid not in EVERGREEN_CURRENT_TIER_IDS:
            if not (is_brand_new and len(scores) >= 1) and not (m.get("openWeights") and len(scores) >= 2):
                continue
        if len(scores) < 2 and mid not in EVERGREEN_CURRENT_TIER_IDS and not is_brand_new:
            continue

        kept.append(m)

    return kept


def main() -> int:
    out_path = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "data", "live-feed.json")
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    feed = build_live_feed()
    if feed["model_count"] < 20:
        print(f"[error] Refusing to write live-feed.json with only {feed['model_count']} models", file=sys.stderr)
        return 1
    with open(out_path, "w", encoding="utf-8") as fh:
        json.dump(feed, fh, ensure_ascii=False, indent=2)
        fh.write("\n")
    print(f"[ok] Wrote {out_path} ({feed['model_count']} models, as_of={feed['as_of']})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
