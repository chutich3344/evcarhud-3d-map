# EVCarHUD — Multi-agent development rules

Applies equally to Codex and Claude Code. Preserve MASTER TASK R14.7–R15.0 and all existing acceptance criteria; this document adds workflow rules, not a replacement roadmap.

## Ownership and takeover
- Read AGENTS.md, CLAUDE.md, AUTO_PROGRESS.md and the existing MASTER TASK before editing. If the current master task is unavailable, recover it from the outgoing agent/user; do not invent or downgrade criteria.
- Run git status --short --branch, git branch --show-current, git rev-parse HEAD, git log -5 --oneline and inspect relevant diffs. Verify checkpoint and APK evidence; never reset or clean unknown work.
- Only one active agent may edit a working tree or module at a time. Confirm outgoing agent has stopped before claiming ownership. Separate worktrees alone do not permit overlapping module edits. ACTIVE_AGENT and STATUS are coordination records, not enforced locks.
- Claim ownership in AUTO_PROGRESS.md (agent, branch, worktree, modules, time, status IN_PROGRESS). If ownership is unclear, stop edits and resolve with outgoing agent/user.
- Resume the exact next task; do not redo accepted work. Preserve HERE Native architecture and free map interaction during navigation; no OSM reintroduction or invented lane data.
## Checkpoint and handoff
- After every checkpoint update AUTO_PROGRESS.md with version, branch, source commit, completed/current/next tasks, changed files, open defects, build and test evidence, APK path, HERE SDK limits and precise takeover steps.
- When nearing quota if detectable, stop new work, preserve changes, review diff and secrets, commit safe source and handoff documentation, record uncommitted work if any, and push only authorized development branch if possible. Do not claim push succeeded without evidence.
- Record build/test separately as PASS, FAIL or NOT TESTED, with commands, environment, evidence and actual APK path/hash if available. Emulator is not physical-device testing. Never claim completion without build and test.
- Release ownership only after writes/builds have stopped; set READY_FOR_HANDOFF or BLOCKED with reason and exact next action. Incoming agent verifies before editing.
## Safety
- Never buy credits, merge main, force push, overwrite old APKs, expose credentials, commit secrets or restricted HERE SDK binaries. Do not change SpeedLimit credentials. Keep versioned APKs and checkpoints separately.
- Preserve R14.2 and all existing baselines. Ask only for access or changes outside authorized scope.
- Keep AGENTS.md and CLAUDE.md identical; update both together.
