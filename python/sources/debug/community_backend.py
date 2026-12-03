# -*- coding: utf-8 -*-
"""
community_backend.py — toàn bộ logic của module Cộng đồng (chạy bằng Chaquopy).

Đặt tại: app/src/main/python/community_backend.py  (cùng thư mục với chat_backend.py,
conversation_backend.py). Chỉ dùng thư viện chuẩn → không cần thêm gì vào build.gradle.

Kotlin (CommunityModel.kt) gọi:  Python.getModule("community_backend").callAttr(fn, *args)
Mọi hàm trả về CHUỖI JSON. Dữ liệu đang nằm trong bộ nhớ (chưa có DB/server):
muốn nối server thật thì chỉ cần thay phần đọc/ghi _GROUPS / _POSTS / _COMMENTS.

LƯU Ý: vai trò thành viên ("Quản trị viên", "Điều hành viên", "Thành viên") được GroupScreen.kt
so sánh trực tiếp với chuỗi "Thành viên" — đổi ở đây thì đổi cả bên đó.
"""
import json
import time

# ───────────── Chủ đề (chip lọc) ─────────────
_CATEGORIES = [("ALL", "Tất cả nhóm"), ("TRAVEL", "Du lịch"), ("FOOD", "Ẩm thực & cà phê")]
_CAT_LABEL = {"TRAVEL": "Du lịch", "FOOD": "Ẩm thực & cà phê"}

_BOOT = time.time()


def _img(seed, w, h):
    # Ảnh mẫu (picsum). Thay bằng link thật khi có server.
    return "https://picsum.photos/seed/%s/%d/%d" % (seed, w, h)


# ───────────── Dữ liệu mẫu: nhóm ─────────────
_GROUPS = {}


def _add_group(gid, name, cat, members, joined, desc, seed):
    _GROUPS[gid] = {
        "id": gid,
        "name": name,
        "category": cat,
        "members": members,
        "joined": joined,
        "description": desc,
        "cover": _img(seed, 600, 410),
        "avatar": _img(seed, 200, 200),
    }


_add_group(1, "Trốn ra biển", "TRAVEL", 12480, True,
           "Vách đá, vịnh nhỏ và những bến cảng ngái ngủ. Chia sẻ những bãi biển bạn vẫn giữ bí mật.",
           "coastal-escapes")
_add_group(2, "Du lịch chậm", "TRAVEL", 8920, True,
           "Ít địa điểm hơn, ở lâu hơn. Tàu hỏa, ngõ nhỏ và những buổi chiều thong thả.",
           "slow-travel")
_add_group(3, "Người yêu cà phê", "FOOD", 15310, True,
           "Quán cà phê địa phương, cà phê pha tại nhà và những thói quen mở đầu một ngày ở nơi mới.",
           "coffee-lovers")
_add_group(4, "Du lịch một mình", "TRAVEL", 21040, False,
           "Mẹo, lưu ý an toàn và bạn đồng hành cho những người thích đi một mình.",
           "solo-travelers")
_add_group(5, "Săn món ăn vặt", "FOOD", 9760, False,
           "Chợ đêm, xe đồ ăn và những quầy mà người địa phương xếp hàng chờ.",
           "street-food")
_add_group(6, "Cung đường núi", "TRAVEL", 6430, False,
           "Đường mòn đi trong ngày, hành trình dài ngày và những khung cảnh xứng đáng với quãng leo.",
           "mountain-trails")

_RULES = [
    "Tử tế và luôn tò mò.",
    "Chỉ chia sẻ những nơi bạn thực sự đã đến.",
    "Không quảng cáo hay tự đánh bóng bản thân.",
]

_PEOPLE = [
    "Sofia Bennett", "Luca Moretti", "Mai Anh Tran", "Marco Rossi", "Elena Park",
    "Noah Becker", "Hana Sato", "Tomás Silva", "Camila Reyes", "Yuki Tanaka",
]

# ───────────── Dữ liệu mẫu: bài viết ─────────────
_POSTS = {}
_COMMENTS = {}
_next_post = [100]
_next_comment = [1000]


def _add_post(pid, gid, author, minutes, text, seed="", tag="", likes=0, comments=0, new=False):
    _POSTS[pid] = {
        "id": pid,
        "group_id": gid,
        "author": author,
        "author_avatar": _img("person-" + author.replace(" ", "-"), 120, 120),
        "created": _BOOT - minutes * 60,
        "text": text,
        "image": _img(seed, 900, 410) if seed else "",
        "tag": tag,
        "likes": likes,
        "liked": False,
        "comment_base": comments,
        "new": new,
        "hidden": False,
    }


# Số bài "mới" mỗi nhóm khớp ảnh thiết kế: Trốn ra biển 2 · Du lịch chậm 5 · Cà phê 1
_add_post(1, 1, "Sofia Bennett", 24,
          "Tìm được một góc yên tĩnh ở Amalfi. Bãi biển bí mật yêu thích của bạn ở đâu?",
          "amalfi-quiet", "", 128, 16, True)  # 16 + 2 bình luận mẫu = 18 như thiết kế
_add_post(2, 3, "Luca Moretti", 60,
          "Thói quen khi đi du lịch: việc đầu tiên là tìm một quán cà phê địa phương. Bạn thường gọi món gì?",
          "", "Thảo luận", 42, 12, True)
_add_post(3, 2, "Mai Anh Tran", 130,
          "Bốn ngày ở Hội An không kế hoạch, không báo thức. Lạc đường có chủ đích thật đáng thử.",
          "hoi-an-lanterns", "", 96, 9, True)
_add_post(4, 1, "Marco Rossi", 300,
          "Chuyến thuyền đến Positano lúc bình minh. Mất ngủ vẫn xứng đáng.",
          "positano-boat", "", 211, 24, True)
_add_post(5, 2, "Elena Park", 420,
          "Hãy ở lại một tuần thay vì một cuối tuần. Bạn sẽ thấy khu phố như đang thở.",
          "", "Mẹo", 64, 7, True)
_add_post(6, 2, "Noah Becker", 700,
          "Chuyến tàu đêm từ Vienna đến Venice. Ghế cạnh cửa sổ, một cuốn sách, và không còn gì phải làm.",
          "night-train", "", 77, 5, True)
_add_post(7, 2, "Hana Sato", 1500,
          "Thị trấn nhỏ nào đã thay đổi cách bạn đi du lịch?",
          "", "Thảo luận", 53, 31, True)
_add_post(8, 2, "Tomás Silva", 1900,
          "Một chuyến tàu điện, một chiếc pastel de nata, một buổi chiều dài ở Lisbon.",
          "lisbon-tram", "", 88, 10, True)
_add_post(9, 3, "Camila Reyes", 2400,
          "Cortado ở Madrid, flat white ở Melbourne. Tách cà phê ngon nhất của bạn ở đâu?",
          "", "Thảo luận", 35, 19, False)
_add_post(10, 1, "Yuki Tanaka", 2900,
          "Một vịnh nhỏ ẩn mình gần Ravello. Mang theo nước, đi sớm và bước chậm trên những bậc thang.",
          "ravello-cove", "", 143, 16, False)
_add_post(11, 4, "Elena Park", 3100,
          "Chuyến đi một mình đầu tiên: từ Lisbon đến Porto bằng tàu. Cứ hỏi tôi bất cứ điều gì.",
          "", "Thảo luận", 71, 22, False)
_add_post(12, 5, "Mai Anh Tran", 3600,
          "Bánh mì ngon nhất Sài Gòn là tiệm không có biển hiệu.",
          "banh-mi", "", 120, 14, False)

_COMMENTS[1] = [
    {"id": 1, "author": "Marco Rossi", "avatar": _img("person-Marco-Rossi", 120, 120),
     "text": "Fiordo di Furore. Đi sớm và nhớ mang nước.", "created": _BOOT - 18 * 60},
    {"id": 2, "author": "Yuki Tanaka", "avatar": _img("person-Yuki-Tanaka", 120, 120),
     "text": "Marina di Praia, không phải bàn.", "created": _BOOT - 10 * 60},
]


# ───────────── Tiện ích định dạng ─────────────
def _dump(obj):
    return json.dumps(obj, ensure_ascii=False)


def _ago(ts):
    s = max(0, int(time.time() - ts))
    if s < 60:
        return "Vừa xong"
    m = s // 60
    if m < 60:
        return "%d phút" % m
    h = m // 60
    if h < 24:
        return "%d giờ" % h
    d = h // 24
    if d < 7:
        return "%d ngày" % d
    return "%d tuần" % (d // 7)


def _members_label(n):
    if n >= 1000:
        return ("%.1fK" % (n / 1000.0)).replace(".0K", "K").replace(".", ",") + " thành viên"
    return "%d thành viên" % n


def _new_count(gid):
    return sum(1 for p in _POSTS.values() if p["group_id"] == gid and p["new"] and not p["hidden"])


def _new_label(g):
    if not g["joined"]:
        return ""
    n = _new_count(g["id"])
    return "Đã xem hết" if n == 0 else "%d bài mới" % n


def _group_json(g):
    return {
        "id": g["id"],
        "name": g["name"],
        "category": g["category"],
        "category_label": _CAT_LABEL.get(g["category"], ""),
        "description": g["description"],
        "cover": g["cover"],
        "avatar": g["avatar"],
        "members": _members_label(g["members"]),
        "joined": g["joined"],
        "new_posts": _new_count(g["id"]) if g["joined"] else 0,
        "new_label": _new_label(g),
    }


def _post_json(p):
    g = _GROUPS[p["group_id"]]
    return {
        "id": p["id"],
        "group_id": g["id"],
        "group_name": g["name"],
        "group_avatar": g["avatar"],
        "author": p["author"],
        "author_avatar": p["author_avatar"],
        "time": _ago(p["created"]),
        "text": p["text"],
        "image": p["image"],
        "tag": p["tag"],
        "likes": p["likes"],
        "liked": p["liked"],
        "comments": p["comment_base"] + len(_COMMENTS.get(p["id"], [])),
        "is_new": p["new"],
    }


def _sorted_posts():
    return sorted(_POSTS.values(), key=lambda p: p["created"], reverse=True)


def _fail(msg):
    return _dump({"ok": False, "error": msg})


# ═════════════════════════════════════════════════════════════
#  API cho Kotlin
# ═════════════════════════════════════════════════════════════
def get_home(category="ALL"):
    """Trang Cộng đồng: chip lọc + nhóm đã tham gia + bài viết (lọc theo chủ đề)."""
    joined = sorted((g for g in _GROUPS.values() if g["joined"]), key=lambda g: g["id"])
    posts = []
    for p in _sorted_posts():
        g = _GROUPS[p["group_id"]]
        if p["hidden"] or not g["joined"]:
            continue
        if category != "ALL" and g["category"] != category:
            continue
        posts.append(_post_json(p))
    return _dump({
        "category": category,
        "chips": [{"key": k, "label": label} for k, label in _CATEGORIES],
        "groups": [_group_json(g) for g in joined],
        "posts": posts,
    })


def get_all_groups(query=""):
    """Màn 'Xem tất cả': mọi nhóm, nhóm đã tham gia xếp trước; tìm theo tên / chủ đề."""
    q = (query or "").strip().lower()
    items = [
        g for g in _GROUPS.values()
        if not q or q in g["name"].lower() or q in _CAT_LABEL.get(g["category"], "").lower()
    ]
    items.sort(key=lambda g: (not g["joined"], g["id"]))
    return _dump({"groups": [_group_json(g) for g in items]})


def get_group(group_id):
    """Trang 1 nhóm: thông tin + bài viết + thành viên + nội quy."""
    g = _GROUPS.get(int(group_id))
    if g is None:
        return _dump({"found": False})
    posts = [_post_json(p) for p in _sorted_posts() if p["group_id"] == g["id"] and not p["hidden"]]
    start = g["id"] % len(_PEOPLE)
    names = (_PEOPLE[start:] + _PEOPLE[:start])[:8]
    members = []
    for i, name in enumerate(names):
        role = "Quản trị viên" if i == 0 else ("Điều hành viên" if i == 1 else "Thành viên")
        members.append({"name": name, "avatar": _img("person-" + name.replace(" ", "-"), 120, 120), "role": role})
    return _dump({
        "found": True,
        "group": _group_json(g),
        "posts": posts,
        "members": members,
        "rules": _RULES,
    })


def mark_seen(group_id):
    """Mở trang nhóm → các bài trong nhóm không còn là 'mới'."""
    gid = int(group_id)
    for p in _POSTS.values():
        if p["group_id"] == gid:
            p["new"] = False
    return _dump({"ok": True})


def toggle_like(post_id):
    p = _POSTS.get(int(post_id))
    if p is None:
        return _fail("Không tìm thấy bài viết.")
    p["liked"] = not p["liked"]
    p["likes"] += 1 if p["liked"] else -1
    return _dump({"ok": True})


def toggle_join(group_id):
    g = _GROUPS.get(int(group_id))
    if g is None:
        return _fail("Không tìm thấy nhóm.")
    g["joined"] = not g["joined"]
    g["members"] += 1 if g["joined"] else -1
    return _dump({"ok": True})


def hide_post(post_id):
    p = _POSTS.get(int(post_id))
    if p is None:
        return _fail("Không tìm thấy bài viết.")
    p["hidden"] = True
    return _dump({"ok": True})


def create_post(group_id, text, image, author, avatar):
    """Đăng bài vào 1 nhóm đã tham gia. image = chuỗi Uri ("" nếu không có ảnh)."""
    g = _GROUPS.get(int(group_id))
    if g is None:
        return _fail("Không tìm thấy nhóm.")
    if not g["joined"]:
        return _fail("Hãy tham gia nhóm trước khi đăng bài.")
    text = (text or "").strip()
    image = image or ""
    if not text and not image:
        return _fail("Hãy viết gì đó hoặc thêm ảnh.")
    pid = _next_post[0]
    _next_post[0] += 1
    _POSTS[pid] = {
        "id": pid,
        "group_id": g["id"],
        "author": (author or "Bạn").strip() or "Bạn",
        "author_avatar": avatar or "",
        "created": time.time(),
        "text": text,
        "image": image,
        "tag": "Thảo luận" if (not image and text.endswith("?")) else "",
        "likes": 0,
        "liked": False,
        "comment_base": 0,
        "new": False,
        "hidden": False,
    }
    return _dump({"ok": True, "id": pid})


def _comments_json(post_id):
    items = []
    for c in _COMMENTS.get(post_id, []):
        items.append({
            "id": c["id"],
            "author": c["author"],
            "avatar": c["avatar"],
            "text": c["text"],
            "time": _ago(c["created"]),
        })
    return _dump({"post_id": post_id, "items": items})


def get_comments(post_id):
    return _comments_json(int(post_id))


def add_comment(post_id, text, author, avatar):
    pid = int(post_id)
    if pid not in _POSTS:
        return _fail("Không tìm thấy bài viết.")
    text = (text or "").strip()
    if text:
        cid = _next_comment[0]
        _next_comment[0] += 1
        _COMMENTS.setdefault(pid, []).append({
            "id": cid,
            "author": (author or "Bạn").strip() or "Bạn",
            "avatar": avatar or "",
            "text": text,
            "created": time.time(),
        })
    return _comments_json(pid)
