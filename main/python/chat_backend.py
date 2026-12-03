"""
chat_backend.py — "bộ não" Python của màn Tin nhắn (Chaquopy chạy file này trong app).

Kotlin KHÔNG tự xử lý dữ liệu chat. Kotlin chỉ gọi 4 hàm bên dưới rồi vẽ kết quả:
    get_chats(tab, query)  -> chuỗi JSON: danh sách chat + số liệu cho các tab
    mark_read(chat_id)     -> đánh dấu đã đọc
    new_chat()             -> tạo cuộc trò chuyện mới (nút soạn tin ở góc phải)
    total_unread()         -> tổng số tin chưa đọc
    get_preview(chat_id)   -> JSON xem trước (giữ vào 1 chat): vài tin gần nhất + menu hành động
    do_action(chat_id,key) -> toggle_read | toggle_pin | toggle_mute | delete

Dữ liệu đang nằm trong bộ nhớ (giống ProfileViewModel). Khi có server/DB thật,
chỉ cần thay phần _chats bằng lời gọi mạng/SQLite ở đây — Kotlin không phải sửa.
"""
import json
import unicodedata
from datetime import datetime, timedelta

_WEEKDAYS = ["Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "CN"]


def _at(hour, minute, days_ago=0):
    d = datetime.now() - timedelta(days=days_ago)
    return d.replace(hour=hour, minute=minute, second=0, microsecond=0)


def _pic(seed):
    return "https://picsum.photos/seed/%s/200/200" % seed


# avatar: link ảnh | "icon:group" | "icon:discord" | "" (hiện chữ cái đầu)
_chats = [
    dict(id=1, name="Nguyễn Minh Anh", preview="Ok, hiểu rồi 👍", ts=_at(16, 32),
         unread=1, kind="direct", friend=True, online=True, avatar=_pic("minh-anh")),
    dict(id=2, name="CLB Trung Quốc UHL", preview="Mai có buổi sinh hoạt nhé mọi người!", ts=_at(15, 20),
         unread=3, kind="group", friend=False, online=False, avatar="icon:group"),
    dict(id=3, name="Trần Đức Anh", preview="Bạn: Được thôi, để mình xem lại...", ts=_at(14, 45),
         unread=0, kind="direct", friend=True, online=False, avatar=_pic("duc-anh-cat")),
    dict(id=4, name="Du lịch Hạ Long 🏔️", preview="Đã có lịch trình mới cho tuần này", ts=_at(13, 12),
         unread=2, kind="group", friend=False, online=False, avatar=_pic("ha-long-bay")),
    dict(id=5, name="Lê Thị Ngọc", preview="Cảm ơn cậu nhé!", ts=_at(12, 30),
         unread=0, kind="direct", friend=True, online=False, avatar=_pic("le-ngoc")),
    dict(id=6, name="Project 2 - DH10A", preview="Nguyễn Minh: File đã được cập nhật", ts=_at(11, 15),
         unread=0, kind="group", friend=False, online=False, avatar="icon:discord"),
    dict(id=7, name="Gia Đình ❤️", preview="Mẹ: Về sớm nhé con", ts=_at(20, 5, days_ago=1),
         unread=0, kind="group", friend=False, online=False, avatar=_pic("family-sunset")),
]
_next_id = 100

for _c in _chats:
    _c.setdefault("pinned", False)
    _c.setdefault("muted", False)

_members = {2: 48, 4: 12, 6: 5, 7: 4}


def _m(text, time, me=False, sender=""):
    return dict(text=text, time=time, me=me, sender=sender)


_messages = {
    1: [_m("Chiều nay cậu rảnh không?", "16:20", sender="Minh Anh"),
        _m("Rảnh nè, có chuyện gì thế?", "16:24", me=True),
        _m("Mình muốn nhờ cậu xem giúp bài thuyết trình", "16:28", sender="Minh Anh"),
        _m("Gửi mình xem nhé, tối nay mình góp ý", "16:30", me=True),
        _m("Ok, hiểu rồi 👍", "16:32", sender="Minh Anh")],
    2: [_m("Thứ 7 này CLB có giao lưu nhé", "14:50", sender="Lan"),
        _m("Mình đăng ký 2 người được không?", "15:02", sender="Hùng"),
        _m("Được bạn nhé, nhớ điền form", "15:10", sender="Chủ nhiệm"),
        _m("Mai có buổi sinh hoạt nhé mọi người!", "15:20", sender="Chủ nhiệm")],
    3: [_m("Cuối tuần đi cà phê không?", "14:30", sender="Đức Anh"),
        _m("Được thôi, để mình xem lại lịch", "14:45", me=True)],
    4: [_m("Mọi người chốt ngày đi Hạ Long chưa?", "12:40", sender="Trang"),
        _m("Mình thấy 20/11 ổn nhất", "12:55", sender="Nam"),
        _m("Đã có lịch trình mới cho tuần này", "13:12", sender="Trang")],
    5: [_m("Cậu gửi mình tài liệu hôm qua nhé", "12:20", me=True),
        _m("Cảm ơn cậu nhé!", "12:30", sender="Ngọc")],
    6: [_m("Mình sửa phần báo cáo chương 3 rồi", "11:05", sender="Minh"),
        _m("File đã được cập nhật", "11:15", sender="Nguyễn Minh")],
    7: [_m("Tối nay con có về ăn cơm không?", "19:50", sender="Mẹ"),
        _m("Dạ con về muộn chút ạ", "19:58", me=True),
        _m("Về sớm nhé con", "20:05", sender="Mẹ")],
}


def format_time(ts, now=None):
    """16:32 · Hôm qua · Thứ 4 · 03/11"""
    now = now or datetime.now()
    days = (now.date() - ts.date()).days
    if days <= 0:
        return ts.strftime("%H:%M")
    if days == 1:
        return "Hôm qua"
    if days < 7:
        return _WEEKDAYS[ts.weekday()]
    return ts.strftime("%d/%m")


def _norm(s):
    """Bỏ dấu tiếng Việt + chữ thường để tìm kiếm 'minh anh' ra 'Minh Anh'."""
    s = s.lower().replace("đ", "d")
    return "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")


def _keep(c, tab, q):
    if tab == "UNREAD" and c["unread"] <= 0:
        return False
    if tab == "GROUP" and c["kind"] != "group":
        return False
    if tab == "FRIENDS" and not c["friend"]:
        return False
    if q and q not in _norm(c["name"]) and q not in _norm(c["preview"]):
        return False
    return True


def get_chats(tab="ALL", query=""):
    tab = str(tab).upper()
    q = _norm(str(query).strip())
    now = datetime.now()
    ordered = sorted(_chats, key=lambda c: c["ts"], reverse=True)
    ordered.sort(key=lambda c: not c.get("pinned", False))  # ghim lên đầu (sort ổn định)
    rows = [
        dict(id=c["id"], name=c["name"], preview=c["preview"], time=format_time(c["ts"], now),
             unread=c["unread"], online=c["online"], avatar=c["avatar"],
             pinned=c.get("pinned", False), muted=c.get("muted", False))
        for c in ordered if _keep(c, tab, q)
    ]
    tabs = dict(
        all_dot=any(c["online"] for c in _chats),
        unread_count=sum(1 for c in _chats if c["unread"] > 0),
        friends_dot=any(c["online"] and c["friend"] for c in _chats),
    )
    return json.dumps(dict(chats=rows, tabs=tabs), ensure_ascii=False)


def mark_read(chat_id):
    for c in _chats:
        if c["id"] == int(chat_id):
            c["unread"] = 0
            return True
    return False


def new_chat():
    global _next_id
    _next_id += 1
    _chats.append(dict(id=_next_id, name="Cuộc trò chuyện mới %d" % (_next_id - 100),
                       preview="Bắt đầu trò chuyện", ts=datetime.now(), unread=0,
                       kind="direct", friend=False, online=False, avatar=""))
    return _next_id


def total_unread():
    return sum(c["unread"] for c in _chats)


def _find(chat_id):
    for c in _chats:
        if c["id"] == int(chat_id):
            return c
    return None


def _actions(c):
    return [
        dict(key="toggle_read", label="Đánh dấu đã đọc" if c["unread"] > 0 else "Đánh dấu chưa đọc", danger=False),
        dict(key="toggle_pin", label="Bỏ ghim" if c.get("pinned") else "Ghim", danger=False),
        dict(key="toggle_mute", label="Bật thông báo" if c.get("muted") else "Tắt thông báo", danger=False),
        dict(key="delete", label="Xóa cuộc trò chuyện", danger=True),
    ]


def get_preview(chat_id):
    """Dữ liệu cho cửa sổ xem trước khi giữ vào 1 cuộc trò chuyện (KHÔNG đánh dấu đã đọc)."""
    c = _find(chat_id)
    if c is None:
        return json.dumps(dict(found=False))
    if c["kind"] == "group":
        subtitle = "Nhóm · %d thành viên" % _members.get(c["id"], 3)
    elif c["online"]:
        subtitle = "Đang hoạt động"
    else:
        subtitle = "Hoạt động gần đây"
    msgs = _messages.get(c["id"], [])[-6:]
    return json.dumps(dict(
        found=True, id=c["id"], name=c["name"], avatar=c["avatar"], online=c["online"],
        subtitle=subtitle, messages=msgs, actions=_actions(c),
    ), ensure_ascii=False)


def do_action(chat_id, key):
    c = _find(chat_id)
    if c is None:
        return False
    key = str(key)
    if key == "toggle_read":
        c["unread"] = 0 if c["unread"] > 0 else 1
    elif key == "toggle_pin":
        c["pinned"] = not c.get("pinned", False)
    elif key == "toggle_mute":
        c["muted"] = not c.get("muted", False)
    elif key == "delete":
        _chats.remove(c)
        _messages.pop(c["id"], None)
    else:
        return False
    return True
