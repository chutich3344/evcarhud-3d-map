"""Test EVCarHUD Auto Runner V1: python -m unittest tests/autorunner/test_runner.py -v"""
import datetime as dt
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "autorunner"))
import runner as R  # noqa: E402

FAKE = Path(__file__).with_name("fake_agent.py")
R18_APK = ROOT / "artifacts" / "HERE-R18.0-489-test.apk"


class Parse(unittest.TestCase):
    ref = dt.datetime(2026, 12, 15, 10, 0, tzinfo=dt.timezone(dt.timedelta(hours=7)))

    def test_in(self):
        t = R.parse_reset("You've hit your usage limit. Try again in 2 hours 5 minutes.", self.ref)
        self.assertEqual(t - self.ref, dt.timedelta(hours=2, minutes=5))
        self.assertEqual(R.parse_reset("try again in 37m", self.ref) - self.ref, dt.timedelta(minutes=37))
        self.assertEqual(R.parse_reset("resets in 1 day", self.ref) - self.ref, dt.timedelta(days=1))

    def test_at(self):
        self.assertEqual(R.parse_reset("You've hit your limit · resets 3pm (Asia/Saigon)", self.ref).hour, 15)
        t = R.parse_reset("try again at 9:30 AM", self.ref)
        self.assertEqual((t.day, t.hour, t.minute), (16, 9, 30))  # đã qua 9:30 hôm nay → ngày mai
        self.assertEqual(R.parse_reset("limit resets at 14:00", self.ref).hour, 14)
        self.assertIsNone(R.parse_reset("resets 3", self.ref))
        self.assertIsNone(R.parse_reset("usage limit reached", self.ref))

    def test_epoch(self):
        t = R.parse_reset("Claude AI usage limit reached|1999999999", self.ref)
        self.assertEqual(int(t.timestamp()), 1999999999)

    def test_classify(self):
        self.assertEqual(R.classify(0, False, "xong, có xử lý rate limit của HERE"), "ok")
        self.assertEqual(R.classify(1, False, "ERROR: You've hit your usage limit"), "limit")
        self.assertEqual(R.classify(0, False, 'x\n{"is_error": true, "result": "You\'ve hit your limit · resets 3pm"}'), "limit")
        self.assertEqual(R.classify(0, False, '{"is_error": false, "result": "PONG"}'), "ok")
        self.assertEqual(R.classify(2, False, "Error: boom"), "error")
        self.assertEqual(R.classify(None, True, "usage limit"), "timeout")
        self.assertEqual(R.classify(1, False, "Your credit balance is too low"), "limit")

    def test_secrets(self):
        d = Path(tempfile.mkdtemp())
        (d / "ok.md").write_text("Bình thường, apiKey lấy từ local.properties", encoding="utf-8")
        (d / "bad.md").write_text("key AIzaSyA1234567890abcdefghijklmnopqrstuv", encoding="utf-8")
        (d / "val.log").write_text("token=Zx9SECRETVALUE1234567", encoding="utf-8")
        (d / "local.properties").write_text("x", encoding="utf-8")
        bad = R.secret_problems(sorted(d.iterdir()), ["Zx9SECRETVALUE1234567"])
        self.assertEqual(sorted(b.split(":")[0] for b in bad), ["bad.md", "local.properties", "val.log"])


class Flow(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="evar-"))
        self.repo = self.tmp / "repo"
        self.repo.mkdir()
        g = lambda *a: subprocess.run(["git", "-C", str(self.repo), *a], check=True, capture_output=True)  # noqa: E731
        g("init", "-q", "-b", "main")
        g("config", "user.email", "t@t"); g("config", "user.name", "t")
        (self.repo / "work.txt").write_text("start\n", encoding="utf-8")
        g("add", "."); g("commit", "-q", "-m", "init")
        g("checkout", "-q", "-b", "work")
        self.plan = self.tmp / "plan.json"
        self.calls = self.tmp / "calls.txt"
        self.calls.write_text("", encoding="utf-8")
        (self.tmp / "drive").mkdir()
        os.environ["FAKE_PLAN"] = str(self.plan)
        os.environ["FAKE_CALLS"] = str(self.calls)
        os.environ["OPENAI_API_KEY"] = "sk-should-be-stripped"
        self.cfg = {
            "work_branch": "work", "main_branch": "main", "agents_order": ["codex", "claude"], "policy": "on_limit",
            "run_timeout_min": 5, "quiet_minutes": 0, "default_cooldown_min": 60, "error_cooldown_min": 30,
            "probe_timeout_s": 60, "max_runs_per_day": {"codex": 4, "claude": 4},
            "initial_gate": {"state": "open"}, "default_task": "test",
            "agents": {a: {"cmd": [sys.executable, str(FAKE), a, "run"], "probe_cmd": [sys.executable, str(FAKE), a, "probe"]}
                       for a in ("codex", "claude")},
            "strip_env": ["OPENAI_API_KEY", "ANTHROPIC_API_KEY"], "protected_paths": ["secret.properties"],
            "activity_ignore": [".git"], "emulator": {"ensure": False},
            "release": {"backend": "folder", "folder": str(self.tmp / "drive"), "root": "EVCarHUD 3D MAP/AUTO RELEASES",
                        "since": "R18.0"},
            "java_home": r"C:\Users\KEVIN\.jdks\jbr-17.0.14",
        }

    def tearDown(self):
        os.environ.pop("OPENAI_API_KEY", None)
        shutil.rmtree(self.tmp, ignore_errors=True)

    def runner(self, **over):
        cfg = dict(self.cfg, **over)
        p = self.tmp / "config.json"
        p.write_text(json.dumps(cfg), encoding="utf-8")
        return R.Runner(self.repo, p, self.tmp / "home")

    def set_plan(self, **plan):
        self.plan.write_text(json.dumps(plan), encoding="utf-8")

    def call_log(self):
        return [l.split() for l in self.calls.read_text(encoding="utf-8").splitlines()]

    def commits(self):
        return subprocess.run(["git", "-C", str(self.repo), "log", "--format=%s"], capture_output=True, text=True).stdout.split("\n")

    def test_ok_then_handoff_on_limit(self):
        self.set_plan(codex_probe=["ok"], codex_run=["limit"], claude_probe=["ok"], claude_run=["ok"])
        r = self.runner()
        self.assertEqual(r.tick(), "limit")
        self.assertEqual(r.state["current_agent"], "claude")
        cu = R.parse_iso(r.state["cooldown_until"]["codex"])
        self.assertAlmostEqual((cu - R.now()).total_seconds() / 60, 125, delta=2)  # "2 hours 5 minutes"
        r2 = self.runner()
        self.assertEqual(r2.tick(), "ok")
        self.assertIn("R99.0 work by claude", self.commits())
        calls = [(c[1], c[2], c[3]) for c in self.call_log()]
        self.assertEqual(calls, [("codex", "probe", "ok"), ("codex", "run", "limit"),
                                 ("claude", "probe", "ok"), ("claude", "run", "ok")])
        self.assertTrue(all(c[5] == "api=False" for c in self.call_log()), "API key phải bị xóa khỏi môi trường")
        note = (self.tmp / "home" / "handoff_note.md").read_text(encoding="utf-8")
        self.assertIn("Claude", note)

    def test_probe_limit_does_not_run_and_both_limited_waits(self):
        self.set_plan(codex_probe=["limit"], claude_probe=["limit_json"])
        r = self.runner()
        self.assertEqual(r.tick(), "quota")
        self.assertEqual([c[2] for c in self.call_log()], ["probe", "probe"])
        # vòng sau: cả hai đang chờ → không gọi CLI nào (không gọi liên tục)
        self.assertEqual(self.runner().tick(), "quota")
        self.assertEqual(len(self.call_log()), 2)
        # hết thời gian chờ codex: gọi thử lại, nếu vẫn hết hạn mức thì không chạy chu kỳ
        r3 = self.runner()
        r3.state["cooldown_until"]["codex"] = R.iso(R.now() - dt.timedelta(minutes=1))
        r3.save()
        self.set_plan(codex_probe=["limit"])
        self.assertEqual(self.runner().tick(), "quota")
        self.assertEqual([c[2] for c in self.call_log()], ["probe", "probe", "probe"])

    def test_timeout_snapshots_wip(self):
        self.set_plan(codex_run=["sleep"])
        r = self.runner(run_timeout_min=0.05)
        t0 = time.time()
        self.assertEqual(r.tick(), "timeout")
        self.assertLess(time.time() - t0, 40)
        run = r.state["runs"][-1]
        self.assertTrue(run["wip"])
        refs = subprocess.run(["git", "-C", str(self.repo), "for-each-ref", "refs/autorunner"], capture_output=True, text=True).stdout
        self.assertIn("refs/autorunner/wip-", refs)
        self.assertIn("work.txt", (self.tmp / "home" / "handoff_note.md").read_text(encoding="utf-8"))

    def test_lock_prevents_parallel_and_recovers_stale(self):
        a, b = self.runner(), self.runner()
        self.assertTrue(a.lock())
        self.assertFalse(b.lock())
        self.assertEqual(b.tick(), "busy")
        a.unlock()
        # khóa của tiến trình đã chết + phiên "running" dở → phục hồi
        (self.tmp / "home" / "lock").write_text(json.dumps({"pid": 999999, "since": "x"}), encoding="utf-8")
        c = self.runner()
        c.state["runs"].append({"agent": "codex", "start": R.iso(R.now()), "outcome": "running"})
        c.save()
        self.set_plan()
        d = self.runner(initial_gate={"state": "hold", "reason": "test"})
        d.state["gate"] = {"state": "hold", "reason": "test"}
        d.save()
        self.assertEqual(self.runner().tick(), "hold")
        self.assertEqual(self.runner().state["runs"][0]["outcome"], "interrupted")

    def test_gate_stop_claim_activity(self):
        r = self.runner()
        r.state["gate"] = {"state": "hold", "reason": "chờ nghiệm thu"}
        r.save()
        self.assertEqual(self.runner().tick(), "hold")
        r = self.runner(); r.state["gate"] = {"state": "open"}; r.save()
        (self.tmp / "home" / "stop").write_text("x", encoding="utf-8")
        self.assertEqual(self.runner().tick(), "stopped")
        (self.tmp / "home" / "stop").unlink()
        r = self.runner(); r.state["claim"] = {"who": "Claude tương tác", "pid": os.getpid(), "since": "now"}; r.save()
        self.assertEqual(self.runner().tick(), "claimed")
        r = self.runner(); r.state["claim"] = None; r.save()
        (self.repo / "new.txt").write_text("đang sửa", encoding="utf-8")
        self.assertEqual(self.runner(quiet_minutes=20).tick(), "active")
        self.assertEqual(len(self.call_log()), 0)

    def test_violation_pauses(self):
        self.set_plan(codex_run=["touch_main"])
        r = self.runner()
        self.assertEqual(r.tick(), "paused")
        self.assertIn("main", self.runner().state["paused"])
        self.assertEqual(self.runner().tick(), "paused")
        subprocess.run(["git", "-C", str(self.repo), "checkout", "-q", "main"], check=True)
        r = self.runner(); r.state["paused"] = None; r.save()
        self.assertEqual(self.runner().tick(), "paused")  # sai nhánh → dừng, không tự checkout

    def test_error_twice_switches(self):
        self.set_plan(codex_run=["error"], claude_run=["ok"])
        self.assertEqual(self.runner().tick(), "error")
        self.assertEqual(self.runner().tick(), "error")
        r = self.runner()
        self.assertEqual(r.state["current_agent"], "claude")
        self.assertEqual(r.tick(), "ok")

    @unittest.skipUnless(R18_APK.exists(), "cần APK R18 thật")
    def test_publish_folder_with_signature_and_secret_block(self):
        art = self.repo / "artifacts"
        (art / "R180").mkdir(parents=True)
        shutil.copyfile(R18_APK, art / R18_APK.name)
        os.utime(art / R18_APK.name, (time.time() - 3600, time.time() - 3600))
        (art / "R180" / "shot.png").write_bytes(b"\x89PNG fake")
        (art / "R180" / "gps.log").write_text("gps PASS", encoding="utf-8")
        (self.repo / "HANDOFF_R18.0.md").write_text("# R18\n\n## Kết quả\n\nPASS\n", encoding="utf-8")
        subprocess.run(["git", "-C", str(self.repo), "commit", "-q", "--allow-empty", "-m", "R18.0 test release"], check=True)
        r = self.runner()
        msgs = r.publish()
        self.assertTrue(any("đã phát hành" in m for m in msgs), msgs)
        dest = self.tmp / "drive" / "EVCarHUD 3D MAP" / "AUTO RELEASES" / "R18.0 (489)"
        for f in ("HERE-R18.0-489-test.apk", "SHA256.txt", "CHANGELOG.md", "HANDOFF_R18.0.md", "TEST_REPORT.md",
                  "evidence/shot.png", "tests/gps.log"):
            self.assertTrue((dest / f).exists(), f)
        self.assertIn("a3d20a95", (dest / "SHA256.txt").read_text(encoding="utf-8"))
        self.assertIn("R18.0 test release", (dest / "CHANGELOG.md").read_text(encoding="utf-8"))
        self.assertIn("R18.0", (self.repo / "LATEST_RELEASE.md").read_text(encoding="utf-8"))
        self.assertEqual(r.publish(), [])  # không phát hành lại
        # phiên bản có bí mật trong tài liệu → chặn
        shutil.copyfile(R18_APK, art / "HERE-R18.1-490-test.apk")
        os.utime(art / "HERE-R18.1-490-test.apk", (time.time() - 3600, time.time() - 3600))
        (self.repo / "HANDOFF_R18.1.md").write_text("apiKey = 'abcdefghijklmnopqrstuvwxyz123456'", encoding="utf-8")
        msgs = r.publish()
        self.assertTrue(any("bí mật" in m for m in msgs), msgs)
        self.assertFalse((self.tmp / "drive" / "EVCarHUD 3D MAP" / "AUTO RELEASES" / "R18.1 (490)").exists())

    @unittest.skipUnless(R18_APK.exists(), "cần APK R18 thật")
    def test_unsigned_apk_rejected(self):
        art = self.repo / "artifacts"
        art.mkdir()
        (art / "HERE-R19.0-500-test.apk").write_bytes(b"PK\x03\x04 not really an apk")
        os.utime(art / "HERE-R19.0-500-test.apk", (time.time() - 3600, time.time() - 3600))
        msgs = self.runner().publish()
        self.assertTrue(any("chữ ký" in m for m in msgs), msgs)


if __name__ == "__main__":
    unittest.main()
