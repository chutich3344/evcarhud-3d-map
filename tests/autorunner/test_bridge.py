"""Test Remote Task Bridge với GitHub giả: python -m unittest tests/autorunner/test_bridge.py -v"""
import json
import os
import sys
import time
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from test_runner import Flow, R  # noqa: E402

import bridge as B  # noqa: E402


class FakeGh:
    def __init__(self):
        self.repo = "o/r"
        self.issues_ = {}
        self.comments_ = {}
        self.labels = {}
        self.closed = []
        self.posted = []
        self.cid = 100
        self.authed = True

    def add_issue(self, n, author, title="Kiểm thử", body="Chạy test", labels=("auto-dev",)):
        self.issues_[n] = {"number": n, "title": title, "body": body, "author": {"login": author},
                           "labels": [{"name": l} for l in labels], "url": f"https://x/{n}", "createdAt": "t"}
        self.comments_[n] = []
        self.labels[n] = set(labels)

    def user_comment(self, n, login, body):
        self.cid += 1
        self.comments_[n].append({"id": self.cid, "body": body, "user": {"login": login}, "created_at": "now"})

    def ready(self):
        return (True, "") if self.authed else (False, "GitHub CLI chưa xác thực")

    def owner(self):
        return "chu"

    def can_approve(self, login):
        return login == "chu"

    def issues(self):
        return [dict(i, labels=[{"name": l} for l in sorted(self.labels[n])]) for n, i in self.issues_.items()
                if n not in self.closed]

    def comments(self, n):
        return list(self.comments_[n])

    def comment(self, n, body):
        self.cid += 1
        self.posted.append((n, body))
        self.comments_[n].append({"id": self.cid, "body": body + "\n" + B.MARK, "user": {"login": "chu"}, "created_at": "now"})

    def set_status(self, n, st):
        self.labels[n] = {l for l in self.labels[n] if not l.startswith("status:")} | {f"status:{st}"}

    def close(self, n, reason="completed"):
        self.closed.append(n)

    def ensure_labels(self):
        pass

    def status(self, n):
        return next((l[7:] for l in self.labels[n] if l.startswith("status:")), None)


class BridgeFlow(Flow):
    def runner(self, **over):
        over.setdefault("bridge", {"enabled": True, "repo": "o/r", "poll_minutes": 0, "max_cycles_per_task": 3})
        r = super().runner(**over)
        r.bridge.gh = self.gh
        return r

    def setUp(self):
        super().setUp()
        self.gh = FakeGh()

    def test_queue_only_owner_or_approved_and_dedupe(self):
        self.gh.add_issue(1, "chu", labels=("auto-dev", "no-code"))
        self.gh.add_issue(2, "la")
        r = self.runner(initial_gate={"state": "hold", "reason": "R18"})
        r.bridge.poll(force=True)
        r.bridge.poll(force=True)
        q = r.bridge.snapshot()["tasks"]
        self.assertEqual(list(q), ["1"])
        self.assertEqual(self.gh.status(1), "queued")
        self.assertEqual(sum(1 for n, b in self.gh.posted if n == 1 and "QUEUED" in b), 1)
        self.gh.user_comment(2, "la", "/approve")
        r.bridge.poll(force=True)
        self.assertNotIn("2", r.bridge.snapshot()["tasks"])
        self.gh.user_comment(2, "chu", "/approve")
        r.bridge.poll(force=True)
        self.assertIn("2", r.bridge.snapshot()["tasks"])

    def test_nocode_task_runs_while_gate_hold_and_finishes_done(self):
        self.gh.add_issue(7, "chu", labels=("auto-dev", "no-code"))
        self.gh.add_issue(8, "chu")  # nhiệm vụ sửa code: phải chờ cổng
        self.set_plan(codex_run=["done_nocode"])
        r = self.runner()
        r.state["gate"] = {"state": "hold", "reason": "R18"}; r.save()
        self.assertEqual(self.runner().tick(), "ok")
        self.assertEqual(self.gh.status(7), "done")
        self.assertIn(7, self.gh.closed)
        done = [b for n, b in self.gh.posted if n == 7 and "DONE" in b][0]
        self.assertNotIn("abcdefghijklmnopqrstu123", done)  # bí mật bị che
        self.assertIn("[ẩn]", done)
        states = [b.split("**")[1] for n, b in self.gh.posted if n == 7 and "**" in b]
        self.assertEqual(states, ["QUEUED", "RUNNING", "TESTING", "DONE"])
        # issue 8 vẫn QUEUED vì cổng đóng
        self.assertEqual(self.runner().tick(), "hold")
        self.assertEqual(self.gh.status(8), "queued")
        self.assertTrue(any("nghiệm thu" in b for n, b in self.gh.posted if n == 8))

    def test_nocode_violation_blocked(self):
        self.gh.add_issue(3, "chu", labels=("auto-dev", "no-code"))
        self.set_plan(codex_run=["done_but_edit"])
        self.runner().tick()
        self.assertEqual(self.gh.status(3), "blocked")
        self.assertTrue(any("no-code" in b and "BLOCKED" in b for n, b in self.gh.posted))

    def test_limit_keeps_task_running_and_other_ai_finishes(self):
        self.gh.add_issue(4, "chu", labels=("auto-dev", "no-code"))
        self.set_plan(codex_run=["limit"], claude_run=["done_nocode"])
        self.assertEqual(self.runner().tick(), "limit")
        self.assertEqual(self.gh.status(4), "running")
        self.assertTrue(any("hết hạn mức" in b for n, b in self.gh.posted))
        self.assertEqual(self.runner().tick(), "ok")
        self.assertEqual(self.gh.status(4), "done")
        self.assertIn("Claude", [b for n, b in self.gh.posted if "DONE" in b][0])

    def test_pause_resume_stop(self):
        self.gh.add_issue(5, "chu", labels=("auto-dev", "no-code"))
        self.gh.user_comment(5, "chu", "/pause")
        self.assertEqual(self.runner().tick(), "paused")
        self.assertEqual(len(self.call_log()), 0)
        self.gh.user_comment(5, "la", "/resume")  # người lạ: bỏ qua
        self.assertEqual(self.runner().tick(), "paused")
        self.gh.user_comment(5, "chu", "/resume")
        self.gh.user_comment(5, "chu", "/stop")
        self.runner().tick()
        self.assertEqual(self.gh.status(5), "blocked")
        self.assertEqual([c for c in self.call_log() if c[2] == "run"], [])

    def test_agent_blocked_and_unauthenticated(self):
        self.gh.add_issue(6, "chu", labels=("auto-dev", "no-code"))
        self.set_plan(codex_run=["blocked"])
        self.runner().tick()
        self.assertEqual(self.gh.status(6), "blocked")
        self.assertTrue(any("cần điện thoại thật" in b for n, b in self.gh.posted))
        self.gh.authed = False
        self.gh.add_issue(9, "chu")
        r = self.runner()
        self.assertEqual(r.bridge.poll(force=True), [])
        self.assertNotIn("9", r.bridge.snapshot()["tasks"])


if __name__ == "__main__":
    unittest.main()
