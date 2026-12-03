"""
notifications_backend.py  —  đặt tại: app/src/main/python/notifications_backend.py

Back-end của màn THÔNG BÁO (mở khi bấm "hạt mầm" ở thanh trên của Home).
Kotlin (NotificationsModel.kt) chỉ giữ state + vẽ UI; toàn bộ logic nằm ở đây:
  - lọc theo tab (All / Likes / Mentions / Comments)
  - tìm kiếm theo tên người / nội dung
  - nhóm theo ngày: Hôm nay / Hôm qua / Trước đó trong tuần / Trước đó
  - định dạng giờ: "2 phút trước", "Hôm qua lúc 18:42", "Thứ Năm lúc 16:20"
  - đánh dấu đã đọc / chưa đọc / đọc tất cả / xóa
  - gắn đích điều hướng cho từng thông báo (profile / home / group / community)

Mọi hàm công khai đều trả về CHUỖI JSON (giống chat_backend / community_backend).
Dữ liệu đang nằm trong bộ nhớ (chưa có DB). Muốn thêm thông báo từ module khác:
    import notifications_backend
    notifications_backend.push("like", "Minh", "đã thích bài viết của bạn.", target="home")
"""
import json
from datetime import datetime, timedelta

# ───────────── Cấu hình ─────────────
# Tab → loại thông báo được giữ lại (None = tất cả)
TABS = {"ALL": None, "LIKES": "like", "MENTIONS": "mention", "COMMENTS": "comment"}

SECTION_TITLES = {
    "today": "Hôm nay",
    "yesterday": "Hôm qua",
    "week": "Trước đó trong tuần",
    "earlier": "Trước đó",
}

# Thứ trong tuần (datetime.weekday(): 0 = Thứ Hai) — tự định nghĩa để không phụ thuộc locale máy
WEEKDAYS = ["Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ nhật"]

# Ảnh mẫu (picsum) — cùng seed với ProfileModel.kt để avatar của Sofia khớp với hồ sơ
AV_SOFIA = "https://picsum.photos/seed/sofia-avatar/400/400"
AV_OLIVER = "https://picsum.photos/seed/oliver-avatar/400/400"
AV_SLOW = "https://picsum.photos/seed/slow-sundays/400/400"

# ───────────── Trạng thái trong bộ nhớ ─────────────
_items = []
_next_id = 1
_seeded = False
_group_cache = {}


def _make(type_, actor, avatar, text, ts, unread, target, group_name=""):
    global _next_id
    n = {
        "id": _next_id,
        "type": type_,
        "actor": actor,
        "avatar": avatar,
        "text": text,
        "ts": ts,
        "unread": unread,
        "target": target,          # profile | home | group | community
        "group_name": group_name,  # dùng khi target == "group"
    }
    _next_id += 1
    return n


def _seed():
    """Dữ liệu mẫu khớp ảnh thiết kế (giờ tính theo thời điểm hiện tại)."""
    now = datetime.now()
    yesterday = now - timedelta(days=1)
    earlier = now - timedelta(days=3)

    def at(day, hour, minute):
        return day.replace(hour=hour, minute=minute, second=0, microsecond=0)

    return [
        _make("like", "Sofia Chen", AV_SOFIA, "và 12 người khác đã thích ảnh của bạn.",
              now - timedelta(minutes=2), True, "profile"),
        _make("mention", "Oliver Park", AV_OLIVER,
              "đã nhắc đến bạn trong một bình luận: \u201cChuyến trốn đi tiếp theo của mình nhỉ?\u201d",
              now - timedelta(hours=1), True, "home"),
        _make("comment", "Oliver Park", AV_OLIVER,
              "đã bình luận bài viết của bạn: \u201cĐúng chất Chủ nhật của mình.\u201d",
              at(yesterday, 18, 42), False, "home"),
        _make("follow", "Sofia Chen", AV_SOFIA, "đã bắt đầu theo dõi bạn.",
              at(yesterday, 9, 15), False, "profile"),
        _make("share", "Slow Sundays", AV_SLOW, "đã chia sẻ ảnh của bạn tới cộng đồng.",
              at(earlier, 16, 20), False, "group", group_name="Slow Sundays"),
    ]


def _ensure():
    global _items, _seeded
    if not _seeded:
        _items = _seed()
        _seeded = True


# ───────────── Giờ / nhóm theo ngày ─────────────
def _clock(ts):
    return ts.strftime("%H:%M")  # 24 giờ: "18:42"


def _section(ts, now):
    days = (now.date() - ts.date()).days
    if days <= 0:
        return "today"
    if days == 1:
        return "yesterday"
    if days < 7:
        return "week"
    return "earlier"


def _time_label(ts, now):
    secs = (now - ts).total_seconds()
    days = (now.date() - ts.date()).days
    if days <= 0:
        if secs < 60:
            return "Vừa xong"
        minutes = int(secs // 60)
        if minutes < 60:
            return "%d phút trước" % minutes
        return "%d giờ trước" % (minutes // 60)
    if days == 1:
        return "Hôm qua lúc %s" % _clock(ts)
    if days < 7:
        return "%s lúc %s" % (WEEKDAYS[ts.weekday()], _clock(ts))
    return "%d tháng %d lúc %s" % (ts.day, ts.month, _clock(ts))


# ───────────── Liên kết với community_backend ─────────────
def _group_id(name):
    """Tìm id nhóm theo tên trong community_backend (để mở đúng trang nhóm). 0 = không thấy."""
    if not name:
        return 0
    if name in _group_cache:
        return _group_cache[name]
    try:
        import community_backend  # cùng thư mục python/
        data = json.loads(community_backend.get_all_groups(name))
        for g in data.get("groups", []):
            if str(g.get("name", "")).strip().lower() == name.strip().lower():
                _group_cache[name] = int(g["id"])
                return _group_cache[name]
    except Exception:
        pass
    return 0


def _public(n, now):
    """Dạng gửi sang Kotlin (đã định dạng giờ, đã quyết định đích điều hướng)."""
    target = n["target"]
    target_id = 0
    if target == "group":
        target_id = _group_id(n.get("group_name", ""))
        if target_id == 0:
            target = "community"  # không tìm thấy nhóm → mở tab Cộng đồng
    return {
        "id": n["id"],
        "type": n["type"],
        "actor": n["actor"],
        "avatar": n["avatar"],
        "text": n["text"],
        "time": _time_label(n["ts"], now),
        "unread": n["unread"],
        "target": target,
        "target_id": target_id,
    }


def _ok():
    return json.dumps({"ok": True})


def _find(nid):
    nid = int(nid)
    for n in _items:
        if n["id"] == nid:
            return n
    return None


# ───────────── API cho Kotlin ─────────────
def get_notifications(tab="ALL", query=""):
    """Danh sách đã lọc + nhóm theo ngày, kèm tổng số chưa đọc (không phụ thuộc tab)."""
    _ensure()
    now = datetime.now()
    kind = TABS.get(str(tab).upper())
    q = (query or "").strip().lower()

    rows = sorted(_items, key=lambda n: n["ts"], reverse=True)
    rows = [
        n for n in rows
        if (kind is None or n["type"] == kind)
        and (not q or q in n["actor"].lower() or q in n["text"].lower())
    ]

    sections = []
    index = {}
    for n in rows:
        key = _section(n["ts"], now)
        if key not in index:
            index[key] = {"key": key, "title": SECTION_TITLES[key], "items": []}
            sections.append(index[key])
        index[key]["items"].append(_public(n, now))

    for s in sections:
        fresh = sum(1 for it in s["items"] if it["unread"])
        s["new_count"] = fresh
        s["new_label"] = "%d mới" % fresh if fresh else ""

    return json.dumps(
        {
            "sections": sections,
            "unread": sum(1 for n in _items if n["unread"]),
            "total": len(_items),
        },
        ensure_ascii=False,
    )


def get_unread_count():
    """Chỉ lấy số chưa đọc (nhẹ) — dùng cho chấm trên hạt mầm ở Home."""
    _ensure()
    return json.dumps({"unread": sum(1 for n in _items if n["unread"])})


def mark_read(nid):
    _ensure()
    n = _find(nid)
    if n:
        n["unread"] = False
    return _ok()


def toggle_read(nid):
    _ensure()
    n = _find(nid)
    if n:
        n["unread"] = not n["unread"]
    return _ok()


def mark_all_read():
    _ensure()
    for n in _items:
        n["unread"] = False
    return _ok()


def delete(nid):
    global _items
    _ensure()
    nid = int(nid)
    _items = [n for n in _items if n["id"] != nid]
    return _ok()


def push(type_, actor, text, avatar="", target="home", group_name=""):
    """Thêm 1 thông báo mới (chưa đọc). type_: like | mention | comment | follow | share."""
    _ensure()
    _items.append(_make(type_, actor, avatar, text, datetime.now(), True, target, group_name))
    return _ok()


def reset():
    """Về lại dữ liệu mẫu (để thử)."""
    global _items, _seeded, _next_id
    _items, _seeded, _next_id = [], False, 1
    _group_cache.clear()
    return _ok()
