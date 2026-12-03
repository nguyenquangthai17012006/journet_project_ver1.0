"""
post_detail_backend.py  →  đặt vào: app/src/main/python/post_detail_backend.py

BACKEND CỦA MÀN "BÀI VIẾT" (PostDetailScreen.kt / PostDetailModel.kt)
Kotlin chỉ giữ state + vẽ UI; mọi logic nằm ở đây:
  • trạng thái bài viết: thích / lưu / đếm (định dạng "2,4K")
  • bình luận: phân trang ("Xem thêm 12 bình luận"), thích, trả lời, xóa, chống spam
  • TÁC VỤ NGẦM: 1 luồng nền (worker) lấy việc từ hàng đợi để
        - ĐĂNG BÀI  (publish_post)  → kiểm tra, làm sạch, gửi, lưu
        - GỬI BÌNH LUẬN (add_comment) → hiện ngay "Đang gửi…", gửi nền, tự thử lại khi lỗi
    Hàng đợi được lưu ra file nên tắt app giữa chừng vẫn gửi tiếp lần mở sau.

Mọi hàm public đều trả về chuỗi JSON (Kotlin parse bằng org.json).
"""
import json
import os
import random
import re
import threading
import time
import queue

# ─────────────────────────── Cấu hình ───────────────────────────
SERVER_URL = ""          # để trống = chạy cục bộ (giả lập gửi). Có server thật thì điền URL vào đây.
MAX_TRIES = 3            # số lần thử gửi trước khi báo lỗi
BACKOFF_SEC = 2.0        # chờ 2s, 4s, ... giữa các lần thử lại
MAX_COMMENT = 300
MAX_POST = 2000
FIRST_PAGE = 3           # số bình luận hiện lúc đầu (như ảnh mẫu)
MORE_PAGE = 12           # mỗi lần "Xem thêm" mở thêm tối đa 12
AUDIENCES = ("Công khai", "Bạn bè", "Chỉ mình tôi")
LINK_BASE = "https://journet.app/p/"

_NAMES = ["Minh Đức", "Huyền Trân", "Đức Anh", "Thu Hà", "Quốc Bảo",
          "Ngọc Lan", "Hải Nam", "Phương Linh", "Tuấn Kiệt", "Bảo Châu"]
_TEXTS = ["Đẹp thật đấy 😍", "Một góc khác quá 😳", "Chill quá bro ơi",
          "Cho mình xin địa điểm với", "Mê quá, cuối tuần này đi thôi!",
          "Ảnh đẹp xỉu 🥹", "Lưu lại đi chơi dần 👍", "Trời ơi xanh quá ❤️",
          "Đi mấy ngày vậy bạn?", "Nhìn là muốn xách balo lên đi liền"]

SORTS = (("top", "Phù hợp nhất"), ("new", "Mới nhất"), ("old", "Cũ nhất"), ("likes", "Nhiều thích nhất"))
MEDIA_TYPES = ("image", "video", "gif")   # loại tệp đính kèm của nút +

SYNTH_BASE = 1_000_000   # id >= SYNTH_BASE là bình luận mẫu sinh tự động (ổn định theo bài + vị trí)

# ─────────────────────────── Trạng thái ───────────────────────────
_lock = threading.RLock()
_q = queue.Queue()
_path = None
_S = None
_worker = None


def _default():
    return {"next_post": 10_000, "next_comment": 1, "next_job": 1,
            "posts": {}, "comments": {}, "clikes": {}, "outbox": [], "published": []}


def _j(o):
    return json.dumps(o, ensure_ascii=False)


def _ready():
    if _S is None:
        raise RuntimeError("post_detail_backend.configure() chưa được gọi")


def _save():
    """Ghi nguyên tử (ghi file tạm rồi đổi tên) để không hỏng dữ liệu nếu app bị tắt giữa chừng."""
    if not _path:
        return
    tmp = _path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(_S, f, ensure_ascii=False)
    os.replace(tmp, _path)


def configure(files_dir):
    """Gọi 1 lần lúc mở màn: nạp dữ liệu, nạp lại việc dở dang, bật luồng nền."""
    global _path, _S
    with _lock:
        if _S is not None:
            return _j({"ok": True})
        _path = os.path.join(str(files_dir), "post_detail.json")
        data = None
        try:
            with open(_path, "r", encoding="utf-8") as f:
                data = json.load(f)
        except Exception:
            data = None
        _S = data if isinstance(data, dict) else _default()
        for k, v in _default().items():
            _S.setdefault(k, v)
        for job in _S["outbox"]:
            if job["status"] in ("queued", "sending"):
                job["status"] = "queued"
                _q.put(job["id"])
        _start_worker()
        _save()
    return _j({"ok": True})


# ─────────────────────────── Định dạng ───────────────────────────
def _fmt(n):
    n = int(n)
    if n >= 1_000_000:
        s = "%.1fM" % (n / 1e6)
    elif n >= 1000:
        s = "%.1fK" % (n / 1000.0)
    else:
        return str(n)
    return s.replace(".0", "").replace(".", ",")      # 2400 → "2,4K"


def _ago(ts):
    d = max(0, int(time.time() - ts))
    if d < 45:
        return "Vừa xong"
    if d < 3600:
        return "%d phút" % max(1, d // 60)
    if d < 86400:
        return "%d giờ" % (d // 3600)
    days = d // 86400
    if days < 7:
        return "%d ngày" % days
    if days < 35:
        return "%d tuần" % (days // 7)
    return "%d tháng" % max(1, days // 30)


def _ago_long(ts):
    s = _ago(ts)
    return s if s == "Vừa xong" else s + " trước"


def _created_from_label(label):
    """'2h' / '5 phút' / '1d' (nhãn giờ của Home) → mốc thời gian tuyệt đối."""
    now = time.time()
    s = (label or "").strip().lower()
    if not s or "vừa" in s:
        return now if "vừa" in s else now - 3600
    m = re.match(r"(\d+)\s*(phút|min|m|giờ|h|ngày|d|tuần|w)", s)
    if not m:
        return now - 3600
    n, u = int(m.group(1)), m.group(2)
    mult = {"phút": 60, "min": 60, "m": 60, "giờ": 3600, "h": 3600,
            "ngày": 86400, "d": 86400, "tuần": 604800, "w": 604800}[u]
    return now - n * mult


def _clean(text, limit):
    t = re.sub(r"[\x00-\x08\x0b\x0c\x0e-\x1f]", "", str(text or ""))
    t = re.sub(r"[ \t]+\n", "\n", t)
    t = re.sub(r"\n{3,}", "\n\n", t).strip()
    return t[:limit]


# ─────────────────────────── Bài viết ───────────────────────────
def _ensure_post(pid, base):
    key = str(pid)
    p = _S["posts"].get(key)
    if p is None:
        if not base:
            return None
        created = _created_from_label(base.get("time", ""))
        total = int(base.get("comments", 0) or 0)
        p = {"author": base.get("author") or "", "avatar": base.get("avatar") or "",
             "text": base.get("text") or "", "images": list(base.get("images") or []),
             "created": created, "audience": "Công khai",
             "likes": int(base.get("likes", 0) or 0), "liked": bool(base.get("liked")),
             "saved": bool(base.get("saved")), "total": total}
        _S["posts"][key] = p
        if pid == 2:                                    # bình luận mẫu giống ảnh thiết kế
            now = time.time()
            seeds = [("Minh Đức", "Đẹp thật đấy 😍", 3700, 12),
                     ("Huyền Trân", "Một góc Hạ Long khác quá 😳", 3650, 8),
                     ("Đức Anh", "Chill quá bro ơi", 3300, 6)]
            _S["comments"][key] = [
                {"id": _next_cid(), "author": a, "avatar": "", "text": t, "ts": now - s,
                 "likes": lk, "liked": False, "mine": False, "status": "sent", "job": 0}
                for a, t, s, lk in seeds]
            p["total"] = max(total, len(seeds))
        _save()
    elif base:                                          # Home là nguồn đúng cho thích / lưu / số thích
        p["liked"] = bool(base.get("liked"))
        p["saved"] = bool(base.get("saved"))
        p["likes"] = int(base.get("likes", p["likes"]) or 0)
    return p


def _next_cid():
    cid = _S["next_comment"]
    _S["next_comment"] = cid + 1
    return cid


def _total(pid, p):
    return max(len(_S["comments"].get(str(pid), [])), p["total"])


def _post_view(pid, p):
    total = _total(pid, p)
    return {"id": pid, "author": p["author"], "avatar": p["avatar"],
            "time": _ago_long(p["created"]), "text": p["text"], "images": p["images"],
            "likes": p["likes"], "likes_label": _fmt(p["likes"]),
            "comments": total, "comments_label": _fmt(total),
            "liked": p["liked"], "saved": p["saved"], "audience": p["audience"]}


def get_post(post_id, base_json=""):
    _ready()
    base = None
    try:
        base = json.loads(base_json) if base_json else None
    except Exception:
        base = None
    pid = int(post_id)
    with _lock:
        p = _ensure_post(pid, base)
        if p is None:
            return _j({"found": False})
        _save()
        return _j({"found": True, "post": _post_view(pid, p)})


def toggle_like(post_id):
    _ready()
    pid = int(post_id)
    with _lock:
        p = _S["posts"].get(str(pid))
        if p is None:
            return _j({"found": False})
        p["liked"] = not p["liked"]
        p["likes"] = max(0, p["likes"] + (1 if p["liked"] else -1))
        _save()
        return _j({"found": True, "post": _post_view(pid, p)})


def toggle_save(post_id):
    _ready()
    pid = int(post_id)
    with _lock:
        p = _S["posts"].get(str(pid))
        if p is None:
            return _j({"found": False})
        p["saved"] = not p["saved"]
        _save()
        return _j({"found": True, "post": _post_view(pid, p)})


def share_payload(post_id):
    """Nội dung cho bảng chia sẻ / sao chép liên kết."""
    _ready()
    pid = int(post_id)
    with _lock:
        p = _S["posts"].get(str(pid))
        if p is None:
            return _j({"found": False})
        link = LINK_BASE + str(pid)
        quote = (p["text"] + "\n\n") if p["text"] else ""
        return _j({"found": True, "link": link,
                   "subject": "%s trên Journet" % p["author"], "body": quote + link})


# ─────────────────────────── Bình luận ───────────────────────────
def _synth(pid, i, p):
    rnd = random.Random(pid * 7919 + i)
    ts = min(time.time() - 60, p["created"] + 600 + i * 330)
    return {"id": SYNTH_BASE + pid * 1000 + i, "author": rnd.choice(_NAMES), "avatar": "",
            "text": rnd.choice(_TEXTS), "ts": ts, "likes": rnd.randint(0, 9),
            "liked": False, "mine": False, "status": "sent"}


def _view(c):
    liked = c.get("liked", False)
    likes = c.get("likes", 0)
    if c["id"] >= SYNTH_BASE:
        liked = _S["clikes"].get(str(c["id"]), False)
        likes += 1 if liked else 0
    return {"id": c["id"], "author": c["author"], "avatar": c.get("avatar", ""),
            "text": c["text"], "time": _ago(c["ts"]), "likes": likes, "likes_label": _fmt(likes),
            "liked": liked, "mine": c.get("mine", False), "status": c.get("status", "sent"),
            "media_uri": c.get("media_uri", ""), "media_type": c.get("media_type", "")}


def _comments_payload(pid, limit, error=""):
    p = _S["posts"].get(str(pid))
    if p is None:
        return {"post_id": pid, "total": 0, "total_label": "0", "items": [], "more_label": "", "error": error,
                "sort": "top", "sorts": []}
    real = _S["comments"].get(str(pid), [])
    total = _total(pid, p)
    limit = max(FIRST_PAGE, int(limit))
    sort = p.get("sort", "top")
    if sort == "top":
        items = list(real[:limit])
        need = min(limit - len(items), max(0, total - len(real)))
        for i in range(max(0, need)):
            items.append(_synth(pid, i, p))
    else:                                   # sắp xếp cần đủ danh sách rồi mới cắt trang
        items = list(real) + [_synth(pid, i, p) for i in range(max(0, total - len(real)))]
        if sort == "new":
            items.sort(key=lambda c: c["ts"], reverse=True)
        elif sort == "old":
            items.sort(key=lambda c: c["ts"])
        elif sort == "likes":
            items.sort(key=lambda c: _view(c)["likes"], reverse=True)
        items = items[:limit]
    remaining = total - len(items)
    more = "Xem thêm %d bình luận" % min(MORE_PAGE, remaining) if remaining > 0 else ""
    return {"post_id": pid, "total": total, "total_label": _fmt(total),
            "items": [_view(c) for c in items], "more_label": more, "error": error,
            "sort": sort, "sorts": [{"key": k, "label": l} for k, l in SORTS]}


def get_comments(post_id, limit=FIRST_PAGE):
    _ready()
    with _lock:
        return _j(_comments_payload(int(post_id), limit))


def _find_comment(pid, cid, p):
    if cid >= SYNTH_BASE:
        i = cid - SYNTH_BASE - pid * 1000
        return _synth(pid, i, p) if i >= 0 else None
    for c in _S["comments"].get(str(pid), []):
        if c["id"] == cid:
            return c
    return None


def add_comment(post_id, text, author, avatar, reply_to, limit, media_uri="", media_type=""):
    """Hiện NGAY (trạng thái 'sending'), việc gửi thật chạy ở luồng nền.
    Có thể đính kèm 1 ảnh / video / gif (media_type: image | video | gif) bằng nút + ."""
    _ready()
    pid = int(post_id)
    with _lock:
        p = _S["posts"].get(str(pid))
        if p is None:
            return _j(_comments_payload(pid, limit, "Không tìm thấy bài viết"))
        t = _clean(text, MAX_COMMENT)
        media_uri = str(media_uri or "").strip()
        media_type = str(media_type or "").strip().lower()
        if media_uri and media_type not in MEDIA_TYPES:
            return _j(_comments_payload(pid, limit, "Tệp đính kèm không hợp lệ"))
        if not media_uri:
            media_type = ""
        if not t and not media_uri:
            return _j(_comments_payload(pid, limit, "Bình luận không được để trống"))
        real = _S["comments"].setdefault(str(pid), [])
        now = time.time()
        mine = [c for c in real if c.get("mine")]
        if len([c for c in mine if now - c["ts"] < 10]) >= 5:
            return _j(_comments_payload(pid, limit, "Bạn gửi quá nhanh, thử lại sau vài giây"))
        if mine and mine[0]["text"] == t and mine[0].get("media_uri", "") == media_uri and now - mine[0]["ts"] < 30:
            return _j(_comments_payload(pid, limit, "Bạn vừa gửi bình luận này rồi"))
        if int(reply_to or 0):
            target = _find_comment(pid, int(reply_to), p)
            if target and t and not t.startswith("@"):
                t = ("@%s %s" % (target["author"], t))[:MAX_COMMENT + 40]
        cid = _next_cid()
        job = _new_job("comment", {"post_id": pid, "comment_id": cid})
        real.insert(0, {"id": cid, "author": str(author) or "Bạn", "avatar": str(avatar or ""),
                        "text": t, "ts": now, "likes": 0, "liked": False, "mine": True,
                        "media_uri": media_uri, "media_type": media_type,
                        "status": "sending", "job": job["id"]})
        p["total"] = _total(pid, p) + 1 if len(real) > p["total"] else p["total"] + 1
        _save()
        _q.put(job["id"])
        return _j(_comments_payload(pid, int(limit) + 1))


def set_comment_sort(post_id, sort, limit):
    """Đổi kiểu sắp xếp: top | new | old | likes."""
    _ready()
    pid = int(post_id)
    with _lock:
        p = _S["posts"].get(str(pid))
        if p is not None:
            p["sort"] = sort if sort in [k for k, _ in SORTS] else "top"
            _save()
        return _j(_comments_payload(pid, limit))


def toggle_comment_like(post_id, comment_id, limit):
    _ready()
    pid, cid = int(post_id), int(comment_id)
    with _lock:
        if cid >= SYNTH_BASE:
            k = str(cid)
            _S["clikes"][k] = not _S["clikes"].get(k, False)
        else:
            for c in _S["comments"].get(str(pid), []):
                if c["id"] == cid:
                    c["liked"] = not c["liked"]
                    c["likes"] = max(0, c["likes"] + (1 if c["liked"] else -1))
        _save()
        return _j(_comments_payload(pid, limit))


def delete_comment(post_id, comment_id, limit):
    """Chỉ xóa được bình luận của chính mình."""
    _ready()
    pid, cid = int(post_id), int(comment_id)
    with _lock:
        p = _S["posts"].get(str(pid))
        real = _S["comments"].get(str(pid), [])
        for c in real:
            if c["id"] == cid and c.get("mine"):
                real.remove(c)
                if p:
                    p["total"] = max(len(real), p["total"] - 1)
                break
        _save()
        return _j(_comments_payload(pid, limit))


# ─────────────────────────── Đăng bài ───────────────────────────
def publish_post(text, image, author, avatar, audience):
    """Kiểm tra + làm sạch nội dung ngay; việc 'gửi' thật chạy nền. Trả về text đã làm sạch cho Kotlin đưa lên Home."""
    _ready()
    t = _clean(text, MAX_POST)
    img = str(image or "").strip()
    if not t and not img:
        return _j({"ok": False, "error": "Hãy viết gì đó hoặc thêm ảnh trước khi đăng"})
    aud = audience if audience in AUDIENCES else "Bạn bè"
    with _lock:
        job = _new_job("post", {"text": t, "image": img, "author": str(author) or "Bạn",
                                "avatar": str(avatar or ""), "audience": aud})
        _save()
        _q.put(job["id"])
        return _j({"ok": True, "job": job["id"], "text": t, "audience": aud})


# ─────────────────────────── Hàng đợi tác vụ ngầm ───────────────────────────
def _new_job(kind, data):
    job = {"id": _S["next_job"], "kind": kind, "data": data, "status": "queued",
           "tries": 0, "error": "", "ts": time.time()}
    _S["next_job"] += 1
    _S["outbox"].append(job)
    done = [j for j in _S["outbox"] if j["status"] == "done"]
    for j in done[:-20]:                                   # chỉ giữ 20 việc đã xong gần nhất
        _S["outbox"].remove(j)
    return job


def _job(job_id):
    for j in _S["outbox"]:
        if j["id"] == job_id:
            return j
    return None


def _start_worker():
    global _worker
    if _worker is not None and _worker.is_alive():
        return
    _worker = threading.Thread(target=_run, name="journet-post-worker", daemon=True)
    _worker.start()


def _run():
    while True:
        job_id = _q.get()
        try:
            _process(job_id)
        except Exception:
            pass                                           # luồng nền không được chết vì 1 việc lỗi


def _process(job_id):
    with _lock:
        job = _job(job_id)
        if job is None or job["status"] in ("done", "failed"):
            return
        job["status"] = "sending"
        job["tries"] += 1
        payload = json.loads(json.dumps(job))
        _save()
    try:
        _deliver(payload)                                  # gọi mạng NGOÀI khóa để không chặn UI
    except Exception as e:
        with _lock:
            job = _job(job_id)
            if job is None:
                return
            if job["tries"] < MAX_TRIES:
                job["status"] = "queued"
                t = threading.Timer(BACKOFF_SEC * job["tries"], _q.put, args=(job_id,))
                t.daemon = True
                t.start()
            else:
                job["status"] = "failed"
                job["error"] = str(e)
                _on_failed(job)
            _save()
        return
    with _lock:
        job = _job(job_id)
        if job is not None:
            job["status"] = "done"
            _on_done(job)
            _save()


def _deliver(job):
    """Chỗ gọi server thật. Chưa có server → giả lập độ trễ mạng."""
    if not SERVER_URL:
        time.sleep(0.6)
        return
    import urllib.request
    req = urllib.request.Request(
        SERVER_URL.rstrip("/") + "/" + job["kind"], data=json.dumps(job["data"]).encode("utf-8"),
        headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=15) as r:
        if r.status >= 300:
            raise RuntimeError("Máy chủ trả mã %d" % r.status)


def _set_comment_status(job, status):
    pid, cid = str(job["data"]["post_id"]), job["data"]["comment_id"]
    for c in _S["comments"].get(pid, []):
        if c["id"] == cid:
            c["status"] = status


def _on_done(job):
    if job["kind"] == "comment":
        _set_comment_status(job, "sent")
    elif job["kind"] == "post":
        d = job["data"]
        new_id = _S["next_post"]
        _S["next_post"] = new_id + 1
        d["post_id"] = new_id
        _S["posts"][str(new_id)] = {
            "author": d["author"], "avatar": d["avatar"], "text": d["text"],
            "images": [d["image"]] if d["image"] else [], "created": time.time(),
            "audience": d["audience"], "likes": 0, "liked": False, "saved": False, "total": 0}
        _S["published"].append(new_id)


def _on_failed(job):
    if job["kind"] == "comment":
        _set_comment_status(job, "failed")


def outbox_status():
    _ready()
    with _lock:
        pending = sum(1 for j in _S["outbox"] if j["status"] in ("queued", "sending"))
        failed = sum(1 for j in _S["outbox"] if j["status"] == "failed")
        failed_posts = sum(1 for j in _S["outbox"] if j["status"] == "failed" and j["kind"] == "post")
        return _j({"pending": pending, "failed": failed, "failed_posts": failed_posts})


def retry_failed():
    """Thử gửi lại mọi việc lỗi (bấm 'Thử lại' ở bình luận)."""
    _ready()
    with _lock:
        for j in _S["outbox"]:
            if j["status"] == "failed":
                j["status"] = "queued"
                j["tries"] = 0
                j["error"] = ""
                if j["kind"] == "comment":
                    _set_comment_status(j, "sending")
                _q.put(j["id"])
        _save()
    return outbox_status()
