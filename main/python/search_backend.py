"""
search_backend.py — logic của module Tìm kiếm (Kotlin chỉ giữ state + vẽ UI).

Đặt tại: app/src/main/python/search_backend.py

Mọi hàm trả về chuỗi JSON (SearchModel.kt parse bằng org.json).
Liên kết với các backend có sẵn (nếu import được, lỗi thì bỏ qua êm):
    - community_backend.get_all_groups(query) -> nhóm  (bấm → GroupScreen)
    - chat_backend.get_chats(tab, query)      -> tin nhắn (bấm → ConversationScreen)
"""
import json
import os
import re
import tempfile
import unicodedata

MAX_HISTORY = 8
HOME_COUNT = 5          # số tài khoản gợi ý hiện ở màn chính (như ảnh)

SUGGESTIONS = [
    "Bạn bè",
    "Nhóm",
    "Hạ Long",
    "Trường Đại học Hạ Long",
    "CLB Tiếng Trung UHL",
]

# ───────────── Dữ liệu mẫu: tài khoản gợi ý theo dõi ─────────────
# avatar: link ảnh | "icon:sailboat" | "" (hiện chữ cái đầu). Thay bằng link thật của bạn.
ACCOUNTS = [
    {"id": 1, "name": "Nguyễn Minh Anh", "subtitle": "Sinh viên · ĐH Hạ Long", "kind": "user",
     "avatar": "https://picsum.photos/seed/minhanh/200/200", "verified": True,
     "keywords": "ban be sinh vien dai hoc ha long uhl"},
    {"id": 2, "name": "Hạ Long Travel", "subtitle": "Khám phá Hạ Long cùng chúng tôi ✨", "kind": "page",
     "avatar": "https://picsum.photos/seed/halong-travel/200/200", "verified": False,
     "keywords": "du lich vinh ha long quang ninh"},
    {"id": 3, "name": "CLB Trung Quốc UHL", "subtitle": "Câu lạc bộ · ĐH Hạ Long", "kind": "club",
     "avatar": "icon:sailboat", "verified": False,
     "keywords": "clb tieng trung trung quoc truong dai hoc ha long uhl cau lac bo"},
    {"id": 4, "name": "Trần Đức Anh", "subtitle": "Sinh viên · ĐH Hạ Long", "kind": "user",
     "avatar": "https://picsum.photos/seed/ducanh-cat/200/200", "verified": False,
     "keywords": "ban be sinh vien dai hoc ha long uhl"},
    {"id": 5, "name": "Du Lịch Quảng Ninh", "subtitle": "Du lịch · Quảng Ninh", "kind": "page",
     "avatar": "https://picsum.photos/seed/quangninh-blossom/200/200", "verified": False,
     "keywords": "du lich ha long quang ninh"},
    # — hiện thêm khi bấm "Xem thêm" —
    {"id": 6, "name": "Lê Thu Hà", "subtitle": "Sinh viên · Khoa Ngôn ngữ Trung", "kind": "user",
     "avatar": "https://picsum.photos/seed/thuha/200/200", "verified": False,
     "keywords": "ban be sinh vien tieng trung uhl"},
    {"id": 7, "name": "Vịnh Hạ Long Official", "subtitle": "Du lịch · Quảng Ninh", "kind": "page",
     "avatar": "https://picsum.photos/seed/vinh-halong/200/200", "verified": True,
     "keywords": "du lich vinh ha long"},
    {"id": 8, "name": "Phạm Quốc Bảo", "subtitle": "Sinh viên · ĐH Hạ Long", "kind": "user",
     "avatar": "https://picsum.photos/seed/quocbao/200/200", "verified": False,
     "keywords": "ban be sinh vien dai hoc ha long uhl"},
    {"id": 9, "name": "Ẩm Thực Hạ Long", "subtitle": "Ẩm thực · Quảng Ninh", "kind": "page",
     "avatar": "https://picsum.photos/seed/amthuc-halong/200/200", "verified": False,
     "keywords": "am thuc an uong ha long quang ninh"},
    {"id": 10, "name": "CLB Tiếng Trung UHL", "subtitle": "Câu lạc bộ · ĐH Hạ Long", "kind": "club",
     "avatar": "icon:sailboat", "verified": False,
     "keywords": "clb tieng trung uhl truong dai hoc ha long cau lac bo"},
]

# Cụm đặc biệt: nối sang backend khác thay vì chỉ lọc tài khoản
#   "ban be" → tài khoản kind=user + tab FRIENDS của chat_backend
#   "nhom"   → toàn bộ nhóm của community_backend
SPECIAL = {
    "ban be": {"kind": "user", "chat_tab": "FRIENDS", "groups_all": False},
    "nhom": {"kind": None, "chat_tab": None, "groups_all": True},
}

# ───────────── Lưu trạng thái (lịch sử + đang theo dõi) ─────────────
_files_dir = None
_state = None


def configure(files_dir):
    """Kotlin gọi 1 lần: thư mục riêng của app (context.filesDir)."""
    global _files_dir, _state
    _files_dir = str(files_dir)
    _state = None
    return json.dumps({"ok": True})


def _path():
    base = _files_dir or tempfile.gettempdir()
    return os.path.join(base, "search_state.json")


def _load():
    global _state
    if _state is not None:
        return _state
    data = {}
    try:
        with open(_path(), "r", encoding="utf-8") as f:
            data = json.load(f)
    except Exception:
        data = {}
    hist = [str(x) for x in data.get("history", []) if str(x).strip()]
    follow = []
    for x in data.get("following", []):
        try:
            follow.append(int(x))
        except Exception:
            pass
    _state = {"history": hist[:MAX_HISTORY], "following": follow}
    return _state


def _save():
    try:
        with open(_path(), "w", encoding="utf-8") as f:
            json.dump(_load(), f, ensure_ascii=False)
    except Exception:
        pass  # không lưu được thì vẫn chạy bình thường trong bộ nhớ


def _dump(obj):
    return json.dumps(obj, ensure_ascii=False)


# ───────────── Tìm kiếm không dấu ─────────────
def _fold(s):
    s = (s or "").replace("đ", "d").replace("Đ", "D")
    s = unicodedata.normalize("NFD", s)
    s = "".join(c for c in s if unicodedata.category(c) != "Mn")
    return re.sub(r"\s+", " ", s).strip().lower()


def _score(acc, q):
    """None = không khớp; số nhỏ = khớp tốt hơn."""
    name = _fold(acc["name"])
    hay = name + " " + _fold(acc["subtitle"]) + " " + acc.get("keywords", "")
    if not all(tok in hay for tok in q.split(" ")):
        return None
    if name.startswith(q):
        return 0
    if q in name:
        return 1
    return 2


def _account_json(acc):
    st = _load()
    return {
        "key": "acc:%d" % acc["id"],
        "id": acc["id"],
        "name": acc["name"],
        "subtitle": acc["subtitle"],
        "avatar": acc["avatar"],
        "verified": acc["verified"],
        "following": acc["id"] in st["following"],
        "can_follow": True,
        "target": "profile",
        "target_id": acc["id"],
    }


# ───────────── API cho Kotlin ─────────────
def get_home(expanded=False):
    """Màn chính: lịch sử, chip gợi ý, tài khoản gợi ý theo dõi."""
    st = _load()
    accs = ACCOUNTS if expanded else ACCOUNTS[:HOME_COUNT]
    return _dump({
        "history": st["history"],
        "suggestions": SUGGESTIONS,
        "accounts": [_account_json(a) for a in accs],
        "has_more": len(ACCOUNTS) > HOME_COUNT,
    })


def search(query):
    """Kết quả khi đang gõ: Tài khoản + Nhóm + Tin nhắn."""
    raw = (query or "").strip()
    q = _fold(raw)
    if not q:
        return _dump({"query": raw, "sections": []})

    special = SPECIAL.get(q)
    sections = []

    # ── Tài khoản ──
    scored = []
    for a in ACCOUNTS:
        if special:
            if special["kind"] and a["kind"] == special["kind"]:
                scored.append((0, a["id"], a))
        else:
            s = _score(a, q)
            if s is not None:
                scored.append((s, a["id"], a))
    scored.sort(key=lambda t: (t[0], t[1]))
    if scored:
        sections.append({"key": "accounts", "title": "Tài khoản",
                         "items": [_account_json(t[2]) for t in scored]})

    # ── Nhóm (community_backend) ──
    groups = _community_groups("" if (special and special["groups_all"]) else raw)
    if special and not special["groups_all"]:
        groups = []
    if groups:
        sections.append({"key": "groups", "title": "Nhóm", "items": groups})

    # ── Tin nhắn (chat_backend) ──
    if special:
        chats = _chat_results(special["chat_tab"], "") if special["chat_tab"] else []
    else:
        chats = _chat_results("ALL", raw)
    if chats:
        sections.append({"key": "chats", "title": "Tin nhắn", "items": chats})

    return _dump({"query": raw, "sections": sections})


def add_history(text):
    text = (text or "").strip()
    if text:
        st = _load()
        key = _fold(text)
        st["history"] = [text] + [h for h in st["history"] if _fold(h) != key]
        st["history"] = st["history"][:MAX_HISTORY]
        _save()
    return _dump({"ok": True})


def remove_history(text):
    st = _load()
    key = _fold(text)
    st["history"] = [h for h in st["history"] if _fold(h) != key]
    _save()
    return _dump({"ok": True})


def clear_history():
    _load()["history"] = []
    _save()
    return _dump({"ok": True})


def toggle_follow(account_id):
    st = _load()
    aid = int(account_id)
    if aid in st["following"]:
        st["following"].remove(aid)
    else:
        st["following"].append(aid)
    _save()
    return _dump({"ok": True, "following": aid in st["following"]})


# ───────────── Nối với backend có sẵn (lỗi → bỏ qua) ─────────────
def _community_groups(query):
    try:
        import community_backend
        data = json.loads(community_backend.get_all_groups(query))
        out = []
        for g in data.get("groups", []):
            sub = g.get("members", "")
            if g.get("joined"):
                sub = (sub + " · Đã tham gia").strip(" ·")
            out.append({
                "key": "grp:%d" % g["id"],
                "id": g["id"],
                "name": g.get("name", ""),
                "subtitle": sub,
                "avatar": g.get("avatar") or g.get("cover") or "",
                "verified": False,
                "following": False,
                "can_follow": False,
                "target": "group",
                "target_id": g["id"],
            })
        return out
    except Exception:
        return []


def _chat_results(tab, query):
    try:
        import chat_backend
        data = json.loads(chat_backend.get_chats(tab, query))
        out = []
        for c in data.get("chats", []):
            out.append({
                "key": "chat:%d" % c["id"],
                "id": c["id"],
                "name": c.get("name", ""),
                "subtitle": c.get("preview", ""),
                "avatar": c.get("avatar", ""),
                "verified": False,
                "following": False,
                "can_follow": False,
                "target": "chat",
                "target_id": c["id"],
            })
        return out
    except Exception:
        return []
