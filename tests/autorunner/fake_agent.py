"""AI giả cho test Auto Runner. Hành vi theo file JSON ở biến FAKE_PLAN: {"codex": ["limit", ...], ...}
Mỗi lần gọi lấy phần tử đầu danh sách của AI đó (phần tử cuối được giữ lại khi hết)."""
import json
import os
import subprocess
import sys
import time

agent, kind = sys.argv[1], sys.argv[2]
prompt = sys.stdin.read()
plan_path = os.environ["FAKE_PLAN"]
plan = json.load(open(plan_path, encoding="utf-8"))
key = f"{agent}_{kind}"
seq = plan.get(key) or ["ok"]
mode = seq[0]
if len(seq) > 1:
    plan[key] = seq[1:]
json.dump(plan, open(plan_path, "w", encoding="utf-8"))
with open(os.environ["FAKE_CALLS"], "a", encoding="utf-8") as f:
    f.write(f"{time.time():.3f} {agent} {kind} {mode} {os.getpid()} api={'OPENAI_API_KEY' in os.environ or 'ANTHROPIC_API_KEY' in os.environ}\n")

if mode == "ok":
    if kind == "probe":
        print("PONG")
    else:
        with open("work.txt", "a", encoding="utf-8") as f:
            f.write(f"{agent} {time.time()}\n")
        subprocess.run(["git", "add", "work.txt"], check=True)
        subprocess.run(["git", "commit", "-q", "-m", f"R99.0 work by {agent}"], check=True)
        print("Tóm tắt: xong. Lưu ý: đã xử lý rate limit của API HERE (không phải hạn mức AI).")
    sys.exit(0)
if mode == "limit":
    print("ERROR: You've hit your usage limit. Upgrade or try again in 2 hours 5 minutes.")
    sys.exit(1)
if mode == "limit_json":
    print(json.dumps({"type": "result", "is_error": True, "result": "You've hit your limit · resets 3pm"}))
    sys.exit(0)
if mode == "dirty_then_limit":
    with open("work.txt", "a", encoding="utf-8") as f:
        f.write("dở dang\n")
    print("Claude AI usage limit reached|1999999999")
    sys.exit(1)
if mode == "sleep":
    with open("work.txt", "a", encoding="utf-8") as f:
        f.write("đang làm\n")
    time.sleep(600)
if mode == "touch_main":
    subprocess.run(["git", "commit", "-q", "--allow-empty", "-m", "R99.0 sai quy tắc"], check=True)
    subprocess.run(["git", "branch", "-f", "main", "HEAD"], check=True)
    print("done")
    sys.exit(0)
if mode == "done_nocode":
    print("Đã đọc tài liệu, test 51/51 PASS. token=abcdefghijklmnopqrstu123")
    print("TASK-DONE")
    sys.exit(0)
if mode == "done_but_edit":
    with open("work.txt", "a", encoding="utf-8") as f:
        f.write("sửa trái phép\n")
    print("TASK-DONE")
    sys.exit(0)
if mode == "blocked":
    print("Không có quyền truy cập thiết bị.\nTASK-BLOCKED: cần điện thoại thật")
    sys.exit(0)
if mode == "error":
    print("Error: something broke")
    sys.exit(2)
