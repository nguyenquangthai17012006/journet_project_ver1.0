# -*- coding: utf-8 -*-
"""
Back-end Python cho MENU (nút 3 gạch ở Home) và các module con mở từ menu:
  Đã lưu · Hoạt động của bạn · Thời gian sử dụng · Cài đặt & quyền riêng tư ·
  Trợ giúp & hỗ trợ · Giới thiệu về Journet · Góp ý · Đăng xuất · Chế độ sáng/tối.
Kotlin (MenuModel.kt) chỉ giữ state + vẽ UI; mọi dữ liệu và logic nằm ở đây.
Dữ liệu lưu trong filesDir/menu_state.json (tồn tại qua các lần mở app).
Mọi hàm trả về chuỗi JSON.
"""
import json
import os
import time
from datetime import date, datetime, timedelta

_DIR = None
_STATE = None

_DEFAULT = {
    "dark": False,
    "logged_in": True,
    "settings": {
        "push": True,
        "private": False,
        "show_online": True,
        "autoplay": True,
        "sound": True,
    },
    "limit_min": 120,          # giới hạn thời gian mỗi ngày (phút), 0 = tắt
    "reminder": True,
    "usage": {},               # "YYYY-MM-DD" -> số giây
    "feedback": [],
}

# ───────────── Menu ─────────────
# key = module sẽ mở (Kotlin ánh xạ key → route)
_MENU = [
    [
        {"key": "community", "icon": "community", "title": "Cộng đồng",
         "subtitle": "Khám phá các cộng đồng bạn quan tâm"},
        {"key": "saved", "icon": "saved", "title": "Đã lưu",
         "subtitle": "Những bài viết, video đã lưu"},
        {"key": "activity", "icon": "activity", "title": "Hoạt động của bạn",
         "subtitle": "Xem lại hoạt động, tương tác của bạn"},
        {"key": "screentime", "icon": "screentime", "title": "Quản lý thời gian sử dụng ứng dụng",
         "subtitle": "Theo dõi và kiểm soát thời gian bạn dùng Journet"},
    ],
    [
        {"key": "settings", "icon": "settings", "title": "Cài đặt & quyền riêng tư", "subtitle": ""},
        {"key": "help", "icon": "help", "title": "Trợ giúp & hỗ trợ", "subtitle": ""},
        {"key": "about", "icon": "about", "title": "Giới thiệu về Journet", "subtitle": ""},
        {"key": "feedback", "icon": "feedback", "title": "Góp ý", "subtitle": ""},
    ],
]


def _path():
    return os.path.join(_DIR or ".", "menu_state.json")


def _save():
    try:
        with open(_path(), "w", encoding="utf-8") as f:
            json.dump(_STATE, f, ensure_ascii=False)
    except OSError:
        pass


def _load():
    global _STATE
    if _STATE is not None:
        return _STATE
    data = {}
    try:
        with open(_path(), "r", encoding="utf-8") as f:
            data = json.load(f)
    except (OSError, ValueError):
        data = {}
    st = json.loads(json.dumps(_DEFAULT))
    for k, v in data.items():
        if k == "settings" and isinstance(v, dict):
            st["settings"].update(v)
        else:
            st[k] = v
    _STATE = st
    return st


def configure(files_dir):
    """Gọi 1 lần: cho Python biết thư mục lưu dữ liệu."""
    global _DIR, _STATE
    _DIR = str(files_dir)
    _STATE = None
    _load()
    return json.dumps({"ok": True, "dark": _STATE["dark"]})


# ───────────── Giao diện sáng / tối ─────────────
def get_theme():
    return json.dumps({"dark": bool(_load()["dark"])})


def set_theme(dark):
    st = _load()
    st["dark"] = bool(dark)
    _save()
    return json.dumps({"dark": st["dark"]})


# ───────────── Menu chính ─────────────
def get_menu():
    st = _load()
    return json.dumps({
        "dark": st["dark"],
        "logged_in": st["logged_in"],
        "profile_label": "Xem trang cá nhân của bạn",
        "sections": _MENU,
        "logout": "Đăng xuất",
    }, ensure_ascii=False)


def logout():
    st = _load()
    st["logged_in"] = False
    _save()
    return json.dumps({"ok": True, "message": "Đã đăng xuất"}, ensure_ascii=False)


def login():
    st = _load()
    st["logged_in"] = True
    _save()
    return json.dumps({"ok": True})


# ───────────── Đã lưu ─────────────
# Danh sách bài đã lưu lấy từ FeedViewModel (Kotlin). Python lo phần lọc / sắp xếp / nhãn.
def filter_saved(posts_json, query):
    posts = json.loads(posts_json)
    q = _fold(query)
    out = [p for p in posts if not q or q in _fold(p.get("text", "") + " " + p.get("author", ""))]
    return json.dumps({
        "items": out,
        "count": len(out),
        "empty": "Chưa có bài viết nào được lưu" if not posts else "Không tìm thấy kết quả",
    }, ensure_ascii=False)


# ───────────── Hoạt động của bạn ─────────────
_ACTIVITY = [
    {"id": 1, "type": "like", "text": "Bạn đã thích bài viết của Sofia", "ago": 0.3},
    {"id": 2, "type": "comment", "text": "Bạn đã bình luận: “Đẹp quá!” ở bài của Minh", "ago": 1.5},
    {"id": 3, "type": "follow", "text": "Bạn đã theo dõi Lan", "ago": 5},
    {"id": 4, "type": "post", "text": "Bạn đã đăng một bài viết mới", "ago": 22},
    {"id": 5, "type": "like", "text": "Bạn đã thích bài viết của Minh", "ago": 27},
    {"id": 6, "type": "join", "text": "Bạn đã tham gia nhóm Du lịch bụi", "ago": 52},
    {"id": 7, "type": "comment", "text": "Bạn đã bình luận ở nhóm Ẩm thực đường phố", "ago": 80},
    {"id": 8, "type": "like", "text": "Bạn đã thích bài viết của Lan", "ago": 200},
]
_ACT_TABS = [("ALL", "Tất cả"), ("LIKE", "Lượt thích"), ("COMMENT", "Bình luận"), ("POST", "Bài viết")]


def get_activity(tab):
    now = datetime.now()
    groups = {}
    order = []
    for a in _ACTIVITY:
        if tab != "ALL" and a["type"] != tab.lower():
            continue
        t = now - timedelta(hours=a["ago"])
        d = (now.date() - t.date()).days
        title = "Hôm nay" if d == 0 else "Hôm qua" if d == 1 else "Trước đó"
        if title not in groups:
            groups[title] = []
            order.append(title)
        groups[title].append({
            "id": a["id"], "type": a["type"], "text": a["text"],
            "time": t.strftime("%H:%M") if d == 0 else t.strftime("%d/%m"),
        })
    return json.dumps({
        "tabs": [{"key": k, "label": l} for k, l in _ACT_TABS],
        "sections": [{"title": t, "items": groups[t]} for t in order],
    }, ensure_ascii=False)


# ───────────── Thời gian sử dụng ─────────────
_session_start = None
_WD = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"]


def session_start():
    global _session_start
    if _session_start is None:
        _session_start = time.time()
    return "{}"


def session_end():
    global _session_start
    if _session_start is not None:
        _add_usage(int(time.time() - _session_start))
        _session_start = None
    return "{}"


def _add_usage(sec):
    st = _load()
    k = date.today().isoformat()
    st["usage"][k] = st["usage"].get(k, 0) + max(0, sec)
    keep = (date.today() - timedelta(days=60)).isoformat()
    st["usage"] = {d: s for d, s in st["usage"].items() if d >= keep}
    _save()


def _fmt(sec):
    m = sec // 60
    if m < 1:
        return "%d giây" % sec if sec else "0 phút"
    h, m = divmod(m, 60)
    return "%d giờ %d phút" % (h, m) if h else "%d phút" % m


def get_screen_time():
    st = _load()
    live = int(time.time() - _session_start) if _session_start else 0
    today = date.today()
    days = []
    total = 0
    for i in range(6, -1, -1):
        d = today - timedelta(days=i)
        sec = st["usage"].get(d.isoformat(), 0) + (live if i == 0 else 0)
        total += sec
        days.append({"label": _WD[d.weekday()], "minutes": round(sec / 60, 1), "today": i == 0})
    today_sec = days[-1]["minutes"] * 60
    limit = int(st["limit_min"])
    over = bool(limit) and today_sec >= limit * 60
    return json.dumps({
        "today": _fmt(int(today_sec)),
        "average": _fmt(int(total / 7)),
        "days": days,
        "limit_min": limit,
        "limit_label": "Không giới hạn" if not limit else _fmt(limit * 60),
        "limit_options": [0, 30, 60, 120, 180],
        "reminder": bool(st["reminder"]),
        "over": over,
        "note": "Bạn đã dùng quá giới hạn hôm nay" if over else "",
    }, ensure_ascii=False)


def set_limit(minutes):
    st = _load()
    st["limit_min"] = int(minutes)
    _save()
    return get_screen_time()


def set_reminder(on):
    st = _load()
    st["reminder"] = bool(on)
    _save()
    return get_screen_time()


# ───────────── Cài đặt & quyền riêng tư ─────────────
_SETTING_ROWS = [
    ("Giao diện", [
        ("dark", "Chế độ tối", "Đổi màu toàn bộ Journet"),
    ]),
    ("Thông báo", [
        ("push", "Thông báo đẩy", "Nhận thông báo lượt thích, bình luận, nhắc đến"),
        ("sound", "Âm thanh", "Phát âm khi có thông báo"),
    ]),
    ("Quyền riêng tư", [
        ("private", "Tài khoản riêng tư", "Chỉ người theo dõi mới xem được bài viết"),
        ("show_online", "Hiện trạng thái hoạt động", "Cho bạn bè thấy khi bạn đang online"),
    ]),
    ("Nội dung", [
        ("autoplay", "Tự phát video", "Tự động phát video khi lướt"),
    ]),
]


def get_settings():
    st = _load()
    out = []
    for title, rows in _SETTING_ROWS:
        out.append({"title": title, "rows": [
            {"key": k, "title": t, "subtitle": s,
             "on": bool(st["dark"] if k == "dark" else st["settings"].get(k, False))}
            for k, t, s in rows
        ]})
    return json.dumps({"groups": out, "language": "Tiếng Việt"}, ensure_ascii=False)


def set_setting(key, on):
    st = _load()
    if key == "dark":
        st["dark"] = bool(on)
    elif key in st["settings"]:
        st["settings"][key] = bool(on)
    _save()
    return get_settings()


# ───────────── Trợ giúp & hỗ trợ ─────────────
_FAQ = [
    ("Làm sao để đăng một bài viết?",
     "Nhấn nút (+) ở thanh dưới, chọn Bài viết, nhập nội dung và nhấn Đăng."),
    ("Làm sao để lưu bài viết?",
     "Nhấn biểu tượng dấu trang ở góc phải thẻ bài viết. Bài đã lưu nằm trong Menu → Đã lưu."),
    ("Làm sao để tham gia một cộng đồng?",
     "Vào tab Cộng đồng, chọn nhóm bạn thích rồi nhấn Tham gia."),
    ("Tôi đổi tên hoặc ảnh đại diện ở đâu?",
     "Vào tab Hồ sơ, nhấn Edit profile, chỉnh sửa rồi nhấn Save."),
    ("Làm sao để bật chế độ tối?",
     "Nhấn biểu tượng mặt trăng ở đầu Menu, hoặc vào Cài đặt & quyền riêng tư → Chế độ tối."),
    ("Làm sao để hạn chế thời gian dùng app?",
     "Vào Menu → Quản lý thời gian sử dụng ứng dụng và đặt giới hạn mỗi ngày."),
]


def get_help(query):
    q = _fold(query)
    items = [{"q": a, "a": b} for a, b in _FAQ if not q or q in _fold(a + " " + b)]
    return json.dumps({
        "items": items,
        "contact": "Cần thêm trợ giúp? Gửi góp ý cho chúng tôi trong Menu → Góp ý.",
        "empty": "Không tìm thấy câu hỏi phù hợp",
    }, ensure_ascii=False)


# ───────────── Giới thiệu ─────────────
def get_about():
    return json.dumps({
        "name": "Journet",
        "tagline": "Collecting places, not things.",
        "version": "1.0.0",
        "description": "Journet là mạng xã hội dành cho những người yêu du lịch: "
                       "chia sẻ hành trình, khám phá địa điểm và kết nối cộng đồng.",
        "rows": [
            {"label": "Phiên bản", "value": "1.0.0"},
            {"label": "Nhà phát triển", "value": "Nhóm Journet"},
            {"label": "Ngôn ngữ", "value": "Tiếng Việt"},
        ],
        "links": ["Điều khoản sử dụng", "Chính sách quyền riêng tư"],
    }, ensure_ascii=False)


# ───────────── Góp ý ─────────────
_FB_TOPICS = [("BUG", "Báo lỗi"), ("IDEA", "Đề xuất tính năng"), ("UI", "Giao diện"), ("OTHER", "Khác")]


def get_feedback_form():
    return json.dumps({
        "topics": [{"key": k, "label": l} for k, l in _FB_TOPICS],
        "min_len": 10, "max_len": 500,
    }, ensure_ascii=False)


def send_feedback(topic, text):
    text = (text or "").strip()
    if len(text) < 10:
        return json.dumps({"ok": False, "error": "Hãy mô tả ít nhất 10 ký tự"}, ensure_ascii=False)
    st = _load()
    st["feedback"].append({"topic": topic, "text": text[:500], "at": datetime.now().isoformat()})
    _save()
    return json.dumps({"ok": True, "message": "Cảm ơn bạn đã góp ý!"}, ensure_ascii=False)


# ───────────── Tiện ích ─────────────
def _fold(s):
    """Bỏ dấu tiếng Việt + chữ thường để tìm không dấu."""
    import unicodedata
    s = unicodedata.normalize("NFD", (s or "").lower().replace("đ", "d"))
    return "".join(c for c in s if unicodedata.category(c) != "Mn").strip()
