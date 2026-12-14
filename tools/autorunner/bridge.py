"""EVCarHUD Auto Runner V1 · Remote Task Bridge (GitHub Issues).

Nhận nhiệm vụ từ Issue mở có label `auto-dev` do chủ repo tạo, hoặc được chủ repo phê duyệt bằng
bình luận `/approve`. Đưa vào hàng đợi, cập nhật trạng thái QUEUED → RUNNING → TESTING → DONE / BLOCKED
bằng label `status:*` và bình luận. Lệnh từ chủ repo (bình luận): /pause, /resume, /stop.

Bridge chỉ đọc/ghi GitHub và file hàng đợi .autorunner/bridge.json (có khóa riêng), không bao giờ đụng
working tree, nên có thể chạy song song với một chu kỳ AI đang build/test mà không ngắt nó.
"""
from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import time
from contextlib import contextmanager
from pathlib import Path

STATUSES = ("queued", "running", "testing", "done", "blocked")
LABEL_COLORS = {"auto-dev": "0e8a16", "no-code": "c5def5", "status:queued": "fbca04", "status:running": "1d76db",
                "status:testing": "5319e7", "status:done": "0e8a16", "status:blocked": "b60205"}
CMD_RE = re.compile(r"^\s*/(pause|resume|stop|approve)\b", re.I | re.M)
MARK = "<!-- evcarhud-autorunner -->"


class GhError(RuntimeError):
    pass


class Gh:
    """Lớp mỏng quanh GitHub CLI đã xác thực (không bao giờ đọc hay in token)."""

    def __init__(self, repo: str, exe: str | None = None):
        self.repo = repo
        self.exe = exe or shutil.which("gh") or next(
            (p for p in (r"C:\Program Files\GitHub CLI\gh.exe",) if Path(p).exists()), "gh")

    def run(self, *args: str, input_text: str | None = None, timeout: int = 120) -> str:
        r = subprocess.run([self.exe, *args], capture_output=True, text=True, encoding="utf-8", errors="replace",
                           input=input_text, timeout=timeout, env={**os.environ, "GH_PROMPT_DISABLED": "1",
                                                                    "NO_COLOR": "1", "GH_NO_UPDATE_NOTIFIER": "1"})
        if r.returncode:
            raise GhError((r.stderr or r.stdout).strip()[-400:])
        return r.stdout

    def api(self, path: str, *extra: str) -> object:
        return json.loads(self.run("api", path, *extra) or "null")

    def ready(self) -> tuple[bool, str]:
        try:
            self.run("auth", "status", "--hostname", "github.com", timeout=30)
        except (GhError, OSError) as ex:
            return False, f"GitHub CLI chưa xác thực: {str(ex)[-160:]}"
        return True, ""

    def owner(self) -> str:
        return self.api(f"repos/{self.repo}")["owner"]["login"]

    def can_approve(self, login: str) -> bool:
        try:
            p = self.api(f"repos/{self.repo}/collaborators/{login}/permission")
            return p.get("permission") in ("admin", "maintain")
        except GhError:
            return False

    def issues(self) -> list[dict]:
        out = self.run("issue", "list", "-R", self.repo, "--label", "auto-dev", "--state", "open", "--limit", "50",
                       "--json", "number,title,body,author,labels,createdAt,url")
        return json.loads(out or "[]")

    def comments(self, number: int) -> list[dict]:
        return self.api(f"repos/{self.repo}/issues/{number}/comments?per_page=100")  # type: ignore[return-value]

    def comment(self, number: int, body: str) -> None:
        self.run("issue", "comment", str(number), "-R", self.repo, "--body-file", "-", input_text=f"{body}\n\n{MARK}")

    def set_status(self, number: int, status: str) -> None:
        rm = ",".join(f"status:{s}" for s in STATUSES if s != status)
        self.run("issue", "edit", str(number), "-R", self.repo, "--add-label", f"status:{status}", "--remove-label", rm)

    def close(self, number: int, reason: str = "completed") -> None:
        self.run("issue", "close", str(number), "-R", self.repo, "--reason", reason)

    def ensure_labels(self) -> None:
        have = {l["name"] for l in json.loads(self.run("label", "list", "-R", self.repo, "--limit", "200", "--json", "name") or "[]")}
        for name, color in LABEL_COLORS.items():
            if name not in have:
                self.run("label", "create", name, "-R", self.repo, "--color", color,
                         "--description", "EVCarHUD Auto Runner")


class Bridge:
    def __init__(self, home: Path, cfg: dict, gh: Gh | None = None, log=print):
        self.home = Path(home)
        self.cfg = cfg.get("bridge", {})
        self.enabled = bool(self.cfg.get("enabled"))
        self.gh = gh or Gh(self.cfg.get("repo", ""))
        self.path = self.home / "bridge.json"
        self.log = log

    # ---------------------------------------------------------- hàng đợi có khóa (an toàn khi chạy song song)

    @contextmanager
    def locked(self, timeout: float = 60):
        lock = self.home / "bridge.lock"
        t0 = time.time()
        while True:
            try:
                fd = os.open(lock, os.O_CREAT | os.O_EXCL | os.O_WRONLY)
                os.write(fd, str(os.getpid()).encode())
                os.close(fd)
                break
            except FileExistsError:
                try:
                    if time.time() - lock.stat().st_mtime > 300:  # khóa bỏ quên
                        lock.unlink(missing_ok=True)
                        continue
                except OSError:
                    pass
                if time.time() - t0 > timeout:
                    raise TimeoutError("bridge.lock bận")
                time.sleep(0.2)
        try:
            data = json.loads(self.path.read_text(encoding="utf-8")) if self.path.exists() else {}
            data.setdefault("tasks", {})
            data.setdefault("seen_comments", [])
            data.setdefault("paused", None)
            yield data
            tmp = self.path.with_suffix(".tmp")
            tmp.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
            os.replace(tmp, self.path)
        finally:
            lock.unlink(missing_ok=True)

    def snapshot(self) -> dict:
        with self.locked() as d:
            return json.loads(json.dumps(d))

    # ---------------------------------------------------------- GitHub → hàng đợi

    def safe_comment(self, number: int, body: str) -> None:
        try:
            self.gh.comment(number, redact(body))
        except GhError as ex:
            self.log(f"bridge: không bình luận được #{number}: {ex}", "WARN")

    def safe_status(self, number: int, status: str) -> None:
        try:
            self.gh.set_status(number, status)
        except GhError as ex:
            self.log(f"bridge: không đổi label #{number}: {ex}", "WARN")

    def poll(self, force: bool = False) -> list[str]:
        """Gọi mỗi tick (≥ poll_minutes giữa hai lần). Trả về danh sách sự kiện."""
        if not self.enabled:
            return []
        events: list[str] = []
        with self.locked() as d:
            last = d.get("last_poll", 0)
            if not force and time.time() - last < self.cfg.get("poll_minutes", 10) * 60 - 30:
                return []
            ok, why = self.gh.ready()
            if not ok:  # không tính là đã kiểm tra: vòng sau thử lại ngay
                if d.get("last_error") != why:
                    self.log(f"bridge: {why}", "WARN")
                d["last_error"] = why
                return []
            d["last_poll"] = time.time()
            d["last_error"] = None
            if not d.get("labels_ok"):
                self.gh.ensure_labels()
                d["labels_ok"] = True
            owner = d.get("owner") or self.gh.owner()
            d["owner"] = owner
            seen = set(d["seen_comments"])
            for iss in self.gh.issues():
                n = str(iss["number"])
                author = (iss.get("author") or {}).get("login", "")
                labels = {l["name"] for l in iss.get("labels", [])}
                comments = self.gh.comments(iss["number"])
                trusted = lambda login: login == owner or self.gh.can_approve(login)  # noqa: E731
                approved = trusted(author) or any(
                    CMD_RE.match(c.get("body", "")) and CMD_RE.match(c["body"]).group(1).lower() == "approve"
                    and trusted(c["user"]["login"]) for c in comments)
                t = d["tasks"].get(n)
                # lệnh mới của chủ repo
                for c in comments:
                    cid = c["id"]
                    if cid in seen or MARK in c.get("body", ""):
                        continue
                    seen.add(cid)
                    m = CMD_RE.match(c.get("body", ""))
                    if not m or not trusted(c["user"]["login"]):
                        continue
                    cmd = m.group(1).lower()
                    if cmd == "pause":
                        d["paused"] = f"/pause từ #{n} lúc {c['created_at']}"
                        events.append("pause")
                        self.safe_comment(iss["number"], "⏸ **PAUSE**: Auto Runner hoàn tất chu kỳ đang chạy (nếu có) rồi tạm dừng, "
                                                         "không nhận chu kỳ mới cho tới khi có `/resume`.")
                    elif cmd == "resume":
                        d["paused"] = None
                        events.append("resume")
                        self.safe_comment(iss["number"], "▶ **RESUME**: Auto Runner tiếp tục hàng đợi.")
                    elif cmd == "stop" and t and t["status"] not in ("done", "blocked"):
                        t["stop"] = True
                        events.append(f"stop #{n}")
                        if t["status"] == "queued":
                            t["status"] = "blocked"
                            self.safe_status(iss["number"], "blocked")
                            self.safe_comment(iss["number"], "⏹ **STOP**: đã gỡ nhiệm vụ khỏi hàng đợi. Trạng thái: BLOCKED.")
                        else:
                            self.safe_comment(iss["number"], "⏹ **STOP** đã nhận: không ngắt build/kiểm thử đang chạy; "
                                                             "chu kỳ hiện tại kết thúc thì nhiệm vụ dừng (BLOCKED), WIP được lưu snapshot.")
                if t is None and approved and not labels & {"status:done", "status:blocked"}:
                    d["tasks"][n] = {"number": iss["number"], "title": iss["title"], "body": iss.get("body") or "",
                                     "url": iss.get("url"), "no_code": "no-code" in labels, "status": "queued",
                                     "queued_at": time.time(), "cycles": 0, "author": author}
                    pos = sum(1 for x in d["tasks"].values() if x["status"] in ("queued", "running"))
                    self.safe_status(iss["number"], "queued")
                    self.safe_comment(iss["number"], f"📥 **QUEUED** · vị trí {pos} trong hàng đợi Auto Runner."
                                      + (" Nhãn `no-code`: chu kỳ không được sửa file mã nguồn." if "no-code" in labels else ""))
                    events.append(f"queued #{n}")
                elif t is None and not approved and n not in d.setdefault("unapproved_noted", []):
                    d["unapproved_noted"].append(n)
                    self.log(f"bridge: bỏ qua #{n} của {author} (chưa được chủ repo phê duyệt)")
                elif t and t["status"] in ("queued", "running"):
                    t["title"], t["body"] = iss["title"], iss.get("body") or ""
            d["seen_comments"] = sorted(seen)[-2000:]
        for e in events:
            self.log(f"bridge: {e}")
        return events

    # ---------------------------------------------------------- hàng đợi → runner

    def paused(self) -> str | None:
        return self.snapshot().get("paused") if self.enabled else None

    def next_task(self, gate_open: bool) -> dict | None:
        """Nhiệm vụ đang chạy dở (ưu tiên) hoặc nhiệm vụ cũ nhất trong hàng đợi. Nhiệm vụ sửa code chờ cổng mở."""
        if not self.enabled:
            return None
        with self.locked() as d:
            tasks = sorted(d["tasks"].values(), key=lambda x: x["queued_at"])
            for t in tasks:
                if t["status"] == "running":
                    return dict(t)
            for t in tasks:
                if t["status"] != "queued":
                    continue
                if not gate_open and not t["no_code"]:
                    if not t.get("gate_noted"):
                        t["gate_noted"] = True
                        self.safe_comment(t["number"], "⏳ Đang chờ người dùng nghiệm thu R18 trên điện thoại. Nhiệm vụ sửa mã nguồn "
                                                       "giữ ở QUEUED; nhiệm vụ có nhãn `no-code` vẫn chạy được.")
                    continue
                return dict(t)
        return None

    def update(self, number: int, **kw) -> dict:
        with self.locked() as d:
            t = d["tasks"][str(number)]
            t.update(kw)
            return dict(t)

    def mark(self, number: int, status: str, comment: str | None = None, close: bool = False) -> None:
        self.update(number, status=status, **({"finished_at": time.time()} if status in ("done", "blocked") else {}))
        self.safe_status(number, status)
        if comment:
            self.safe_comment(number, comment)
        if close:
            try:
                self.gh.close(number, "completed" if status == "done" else "not planned")
            except GhError as ex:
                self.log(f"bridge: không đóng được #{number}: {ex}", "WARN")


# ---------------------------------------------------------------- tiện ích

SECRETISH = re.compile(r"(AIza[0-9A-Za-z_\-]{35}|gh[pousr]_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9_\-]{20,}|"
                       r"(?i:(?:api[_.]?key|access[_.]?key[_.]?(?:id|secret)|token|secret|password)\s*[:=]\s*)\S{12,})")


def redact(text: str, extra: list[str] | None = None) -> str:
    text = SECRETISH.sub("[ẩn]", text)
    for v in extra or []:
        if v:
            text = text.replace(v, "[ẩn]")
    return text


TASK_RE = re.compile(r"TASK-(DONE|BLOCKED|CONTINUE)\b[:\s]*(.*)", re.I)


def task_marker(output: str) -> tuple[str, str]:
    """Đọc dấu kết thúc AI in ra: TASK-DONE / TASK-BLOCKED: lý do / TASK-CONTINUE."""
    tail = output[-12000:]
    try:
        i = tail.rfind("\n{")
        j = json.loads(tail[i + 1:] if i >= 0 else tail[tail.find("{"):])
        if isinstance(j, dict) and "result" in j:
            tail = str(j["result"])
    except (ValueError, AttributeError):
        pass
    found = TASK_RE.findall(tail)
    if not found:
        return "continue", ""
    kind, rest = found[-1]
    return kind.lower(), rest.strip().splitlines()[0][:300] if rest.strip() else ""


def summary_of(output: str, limit: int = 2500) -> str:
    tail = output[-12000:]
    try:
        i = tail.rfind("\n{")
        j = json.loads(tail[i + 1:] if i >= 0 else tail[tail.find("{"):])
        if isinstance(j, dict) and "result" in j:
            return str(j["result"])[-limit:]
    except (ValueError, AttributeError):
        pass
    m = tail.rfind("\ncodex\n")
    return (tail[m + 7:] if m >= 0 else tail)[-limit:].strip()
