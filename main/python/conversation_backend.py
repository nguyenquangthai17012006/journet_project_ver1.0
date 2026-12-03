# -*- coding: utf-8 -*-
"""
conversation_backend.py  —  BACK-END cho màn hình nhắn tin 1-1 (ConversationScreen.kt)

Đặt file này cạnh chat_backend.py:  app/src/main/python/conversation_backend.py

Kotlin gọi qua Chaquopy:
    Python.getInstance().getModule("conversation_backend").callAttr("get_messages", chatId)

Mọi hàm công khai đều trả về CHUỖI JSON dạng:
    {"items": [ {...date...}, {...msg...}, ... ]}

Dữ liệu đang lưu trong bộ nhớ (mất khi tắt app) — giống ChatModel/ProfileModel hiện tại.
Muốn lưu thật: thay _store bằng sqlite3 (có sẵn trong Python của Chaquopy).
"""

import json
import random
import time
import urllib.error
import urllib.request
from datetime import datetime

# Bật để mỗi cuộc trò chuyện mới mở lần đầu có sẵn hội thoại mẫu giống ảnh thiết kế.
SEED_DEMO = True

# Lấy nội dung ban đầu của hội thoại từ chính sảnh tin nhắn (chat_backend.get_preview) để
# danh sách và hội thoại KHỚP nhau. Lỗi / không có → quay về hội thoại mẫu (SEED_DEMO).
SEED_FROM_CHAT_LIST = True

# Hai tin cách nhau từ ngần này giây trở lên thì chèn nhãn ngày giờ ("Hôm nay, 14:32").
GAP_SECONDS = 60 * 60

_store = {}      # chat_id -> list[dict]
_dirty = set()   # chat_id đã có tin mới gửi/nhận trong hội thoại → sảnh phải hiện tin đó

# ───────────── Cấu hình AI (Kotlin gọi configure() 1 lần khi mở màn) ─────────────
DEFAULT_API_URL = "https://api.anthropic.com/v1/messages"
DEFAULT_MODEL = "claude-haiku-5-5"      # nhanh + rẻ, hợp với chat; đổi sang claude-sonnet-5-5 nếu muốn thông minh hơn
HISTORY_LIMIT = 20                      # số tin gần nhất gửi kèm làm ngữ cảnh
_cfg = {"key": "", "url": DEFAULT_API_URL, "model": DEFAULT_MODEL}
_next_id = 1

_AUTO_REPLIES = [
    "Ok nha 👍",
    "Hihi, được đó!",
    "Chờ tớ chút nhé",
    "Tuyệt quá, hẹn gặp cậu sau ☕",
    "Ừm, tớ cũng nghĩ vậy",
    "Haha thật á?",
]


# ───────────────────────── Tiện ích nội bộ ─────────────────────────
def _new_id():
    global _next_id
    i = _next_id
    _next_id += 1
    return i


def _make(type_, me, ts, text="", image="", voice_sec=0, wave=None, status="seen"):
    return {
        "id": _new_id(),
        "type": type_,              # text | image | voice
        "me": bool(me),
        "ts": int(ts),
        "text": text,
        "image": image,
        "voice_sec": int(voice_sec),
        "wave": list(wave or []),
        "status": status,           # sent | seen
        "reactions": [],            # [{"emoji": "❤️", "me": bool}] — mỗi người tối đa 1 cảm xúc / tin
    }


def _hm(ts):
    return datetime.fromtimestamp(ts).strftime("%H:%M")


def _date_label(ts):
    d = datetime.fromtimestamp(ts)
    days = (datetime.now().date() - d.date()).days
    hm = d.strftime("%H:%M")
    if days == 0:
        return "Hôm nay, " + hm
    if days == 1:
        return "Hôm qua, " + hm
    return d.strftime("%d/%m/%Y") + ", " + hm


def _seed():
    t0 = int(time.time()) - 3 * 3600
    wave = [3, 6, 4, 8, 5, 9, 4, 7, 10, 6, 4, 8, 5, 3, 6, 4, 2, 3]
    msgs = [
        _make("text", False, t0, "Ê, cậu rảnh không?"),
        _make("text", True, t0 + 40, "Có, sao thế?"),
        _make("text", False, t0 + 120, "Đi cafe không? ☕"),
        _make("text", True, t0 + 170, "Được đó, tầm mấy giờ?"),
        _make("text", False, t0 + 300, "Khoảng 7h nhé, chờ tớ xíu"),
        _make("image", True, t0 + 2400,
              image="https://picsum.photos/seed/halong-bay/800/540"),
        _make("voice", False, t0 + 2580, voice_sec=12, wave=wave),
        _make("text", True, t0 + 2640, "Ok, hiểu rồi 👍"),
    ]
    # Cảm xúc mẫu: bạn thả 😂 vào "Đi cafe không?", người kia thả ❤️ vào tấm ảnh
    msgs[2]["reactions"] = [{"emoji": "😂", "me": True}]
    msgs[5]["reactions"] = [{"emoji": "❤️", "me": False}]
    return msgs


def _aggregate(m):
    """Gộp cảm xúc theo emoji: [{"emoji", "count", "mine"}]"""
    out = {}
    for r in m["reactions"]:
        d = out.setdefault(r["emoji"], {"emoji": r["emoji"], "count": 0, "mine": False})
        d["count"] += 1
        d["mine"] = d["mine"] or r["me"]
    return list(out.values())


def _seed_from_chat_list(chat_id):
    """Dùng đúng các tin đang hiện ở khung 'xem trước' của sảnh làm nội dung ban đầu.
    Giờ tin cuối lấy theo cột giờ của sảnh nếu có dạng HH:MM. Mọi lỗi → None (dùng mẫu)."""
    try:
        import chat_backend  # cùng thư mục python/ của Chaquopy
        pv = json.loads(chat_backend.get_preview(chat_id))
        raw = pv.get("messages") or []
        if not pv.get("found", True) or not raw:
            return None
        end = time.time() - 120
        try:
            lst = json.loads(chat_backend.get_chats("ALL", ""))
            label = next((c.get("time", "") for c in lst["chats"] if c.get("id") == chat_id), "")
            hh, mm = [int(x) for x in label.strip().split(":")]
            t = datetime.now().replace(hour=hh, minute=mm, second=0, microsecond=0).timestamp()
            if t <= time.time():
                end = t
        except Exception:
            pass
        n = len(raw)
        return [
            _make("text", bool(m.get("me", False)), end - (n - 1 - i) * 60, str(m.get("text", "")))
            for i, m in enumerate(raw)
        ]
    except Exception:
        return None


def _messages(chat_id):
    chat_id = int(chat_id)
    if chat_id not in _store:
        seeded = _seed_from_chat_list(chat_id) if SEED_FROM_CHAT_LIST else None
        if seeded is None:
            seeded = _seed() if SEED_DEMO else []
        _store[chat_id] = seeded
    return _store[chat_id]


def _ai_enabled():
    # Bật khi có API key, hoặc khi trỏ sang server trung gian của bạn (proxy giữ key)
    return bool(_cfg["key"]) or _cfg["url"] != DEFAULT_API_URL


def _history(msgs):
    """Đổi hội thoại thành messages của API: bắt đầu bằng 'user', gộp các lượt liên tiếp cùng vai."""
    out = []
    for m in msgs[-HISTORY_LIMIT:]:
        if m["type"] == "image":
            text = "[đã gửi một bức ảnh]"
        elif m["type"] == "voice":
            text = "[đã gửi một tin nhắn thoại %d giây]" % m["voice_sec"]
        else:
            text = m["text"]
        role = "user" if m["me"] else "assistant"
        if out and out[-1]["role"] == role:
            out[-1]["content"] += "\n" + text
        else:
            out.append({"role": role, "content": text})
    while out and out[0]["role"] != "user":
        out.pop(0)
    return out


def _ai_reply(msgs, name):
    """Gọi API, trả về câu trả lời (str). Lỗi thì ném exception để auto_reply dùng câu mẫu."""
    history = _history(msgs)
    if not history or history[-1]["role"] != "user":
        raise ValueError("không có tin nào của người dùng để trả lời")
    system = (
        "Bạn là trợ lý AI trong ứng dụng nhắn tin Journet, đang trò chuyện trong cuộc hội thoại tên '%s'. "
        "Trả lời bằng ngôn ngữ người dùng đang dùng (mặc định tiếng Việt), thân thiện, tự nhiên, "
        "ngắn gọn 1-2 câu như một tin nhắn chat, có thể dùng emoji vừa phải. Không dùng markdown. "
        "Nếu được hỏi, hãy thành thật nói rằng bạn là AI." % (name or "Journet")
    )
    body = json.dumps({
        "model": _cfg["model"], "max_tokens": 300, "system": system, "messages": history,
    }).encode("utf-8")
    headers = {"content-type": "application/json", "anthropic-version": "2023-06-01"}
    if _cfg["key"]:
        headers["x-api-key"] = _cfg["key"]
    req = urllib.request.Request(_cfg["url"], data=body, headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=25) as r:
            data = json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raise RuntimeError("HTTP %d %s" % (e.code, e.read()[:160].decode("utf-8", "replace")))
    text = "".join(b.get("text", "") for b in data.get("content", []) if b.get("type") == "text").strip()
    if not text:
        raise ValueError("API trả về nội dung rỗng")
    return text


def _payload(chat_id, ai_error=""):
    msgs = _messages(chat_id)
    items = []
    prev = None
    for i, m in enumerate(msgs):
        if prev is None or m["ts"] - prev["ts"] >= GAP_SECONDS:
            items.append({
                "key": "d%d" % m["id"],
                "kind": "date",
                "label": _date_label(m["ts"]),
            })
        nxt = msgs[i + 1] if i + 1 < len(msgs) else None
        end_of_block = nxt is None or nxt["ts"] - m["ts"] >= GAP_SECONDS
        items.append({
            "key": "m%d" % m["id"],
            "id": m["id"],
            "kind": "msg",
            "type": m["type"],
            "me": m["me"],
            "text": m["text"],
            "time": _hm(m["ts"]),
            # Giờ hiện dưới ảnh / thoại / tin cuối cùng của mỗi đoạn
            "show_time": m["type"] != "text" or end_of_block,
            "status": m["status"],
            "image": m["image"],
            "voice_sec": m["voice_sec"],
            "wave": m["wave"],
            "reactions": _aggregate(m),
        })
        prev = m
    return json.dumps({"items": items, "ai": _ai_enabled(), "ai_error": ai_error}, ensure_ascii=False)


# ───────────────────────── API cho Kotlin ─────────────────────────
def configure(api_key="", api_url="", model=""):
    """Nhận cấu hình AI từ Kotlin (AiConfig). Để trống key + url mặc định = tắt AI, dùng câu trả lời mẫu."""
    _cfg["key"] = (api_key or "").strip()
    _cfg["url"] = (api_url or "").strip() or DEFAULT_API_URL
    _cfg["model"] = (model or "").strip() or DEFAULT_MODEL
    return json.dumps({"ai": _ai_enabled()})


def get_messages(chat_id):
    """Tải toàn bộ hội thoại (đã chèn nhãn ngày giờ)."""
    return _payload(chat_id)


def send_text(chat_id, text):
    """Gửi tin nhắn chữ. Tin rỗng bị bỏ qua."""
    text = (text or "").strip()
    if text:
        _messages(chat_id).append(_make("text", True, time.time(), text, status="sent"))
        _dirty.add(int(chat_id))
    return _payload(chat_id)


def send_image(chat_id, uri):
    """Gửi ảnh (uri: content://... từ Photo Picker hoặc link http)."""
    uri = (uri or "").strip()
    if uri:
        _messages(chat_id).append(_make("image", True, time.time(), image=uri, status="sent"))
        _dirty.add(int(chat_id))
    return _payload(chat_id)


def auto_reply(chat_id, name=""):
    """Đối phương 'xem' mọi tin của mình rồi trả lời: bằng AI nếu đã cấu hình, ngược lại câu mẫu.
    Nếu gọi AI lỗi thì vẫn trả lời bằng câu mẫu và báo lỗi qua trường ai_error."""
    msgs = _messages(chat_id)
    for m in msgs:
        if m["me"]:
            m["status"] = "seen"
    text, err = None, ""
    if _ai_enabled():
        try:
            text = _ai_reply(msgs, name)
        except Exception as e:  # mạng, key sai, hết hạn mức...
            err = "%s: %s" % (type(e).__name__, e)
    # Thỉnh thoảng đối phương thả cảm xúc vào tin cuối của bạn
    mine = [m for m in msgs if m["me"]]
    if mine and random.random() < 0.5 and not any(not r["me"] for r in mine[-1]["reactions"]):
        mine[-1]["reactions"].append({"emoji": random.choice(["❤️", "😂", "👍", "😮"]), "me": False})
    msgs.append(_make("text", False, time.time(), text or random.choice(_AUTO_REPLIES)))
    _dirty.add(int(chat_id))
    return _payload(chat_id, ai_error=err)


def react(chat_id, msg_id, emoji):
    """Thả cảm xúc vào 1 tin. Chọn lại đúng emoji đang thả = gỡ; chọn emoji khác = đổi."""
    emoji = (emoji or "").strip()[:8]
    for m in _messages(chat_id):
        if m["id"] == int(msg_id):
            mine = [r for r in m["reactions"] if r["me"]]
            others = [r for r in m["reactions"] if not r["me"]]
            if emoji and not (mine and mine[0]["emoji"] == emoji):
                others.append({"emoji": emoji, "me": True})
            m["reactions"] = others
            break
    return _payload(chat_id)


# ═════════════════ LIÊN KẾT VỚI SẢNH TIN NHẮN (ChatModel.kt) ═════════════════
# ChatViewModel nhận JSON từ chat_backend rồi cho đi qua 2 hàm dưới đây.
# Chỉ những cuộc trò chuyện đã có tin mới (gửi/nhận) trong màn hội thoại bị ghi đè;
# phần còn lại giữ nguyên. Lỗi gì thì Kotlin dùng lại JSON gốc, sảnh không bao giờ hỏng.

def _plain(m):
    """Nội dung 1 tin dạng chữ (cho dòng xem trước)."""
    if m["type"] == "image":
        return "📷 Ảnh"
    if m["type"] == "voice":
        return "🎤 Tin nhắn thoại"
    return m["text"]


def _list_time(ts):
    """Cột giờ ở sảnh: hôm nay = HH:MM, hôm qua, còn lại dd/MM."""
    d = datetime.fromtimestamp(ts)
    days = (datetime.now().date() - d.date()).days
    if days == 0:
        return d.strftime("%H:%M")
    if days == 1:
        return "Hôm qua"
    return d.strftime("%d/%m")


def decorate_chats(chats_json):
    """Nhận JSON của chat_backend.get_chats → ghi đè dòng xem trước + giờ, đẩy chat mới nhắn lên đầu."""
    o = json.loads(chats_json)
    chats = o.get("chats", [])
    last_ts = {}
    for c in chats:
        cid = c.get("id")
        if cid in _dirty and _store.get(cid):
            last = _store[cid][-1]
            c["preview"] = ("Bạn: " if last["me"] else "") + _plain(last)
            c["time"] = _list_time(last["ts"])
            c["unread"] = 0
            last_ts[cid] = last["ts"]
    pinned = [c for c in chats if c.get("pinned")]
    rest = [c for c in chats if not c.get("pinned")]
    fresh = sorted((c for c in rest if c["id"] in last_ts), key=lambda c: -last_ts[c["id"]])
    older = [c for c in rest if c["id"] not in last_ts]
    o["chats"] = pinned + fresh + older
    return json.dumps(o, ensure_ascii=False)


def decorate_preview(preview_json, limit=5):
    """Nhận JSON của chat_backend.get_preview → thay bằng vài tin gần nhất thật của hội thoại."""
    o = json.loads(preview_json)
    cid = o.get("id")
    if o.get("found", True) and cid in _dirty and _store.get(cid):
        o["messages"] = [
            {"text": _plain(m), "me": m["me"], "sender": ""} for m in _store[cid][-limit:]
        ]
    return json.dumps(o, ensure_ascii=False)
