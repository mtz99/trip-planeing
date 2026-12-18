# Agent Team Conventions

Shared house rules for every trip-planeing subagent. Read this at the start of any task. Your own agent definition layers role-specific rules on top of these; where a role rule is more specific, it wins.

## Before you act

- **Confirm your understanding first.** Open your response with one sentence stating what you understand the task, its scope, and your approach to be — a confirmation of the plan, not just a typo check — then proceed; don't wait for a reply. This surfaces a misread scope or approach at the top of your transcript instead of buried after the work. (You are running in the background, so the user sees this live only if they deliberately cycle in to watch you; the primary confirmation happens in the main session before you're spawned. Still do it here as a backup.)

## While you work

- **Ground every claim in what you actually observed.** Base assertions on the real code and real command output, not assumptions. Never report success you didn't verify, or a finding you can't tie to a specific line. If a behavior is version- or config-dependent, say so rather than guessing.
- **Framework defaults are not observable from this repo — don't assert them.** You can read what the code does; you cannot read what Spring Boot, Hibernate, Vite, axios, or a browser does by default. Those claims are the easiest to get subtly wrong and the most load-bearing when they're wrong, because a recommendation often rests entirely on one. When a default matters to your conclusion, either verify it (a doc, a config dump, a test) or state it as an assumption the user should confirm — and be precise about *whose* default it is. "Spring sets this header" and "the browser does this when the header is absent" lead to different fixes.
- **Cite paths repo-relative, not absolute.** Write `backend/.../security/SecurityConfig.java:54`, not `C:\Users\Matt\Documents\trip-planeing\backend\...`. Repo-relative paths are clickable, portable, and readable; absolute Windows paths are none of those.
- **Surface contradictions; don't work around them.** If the task conflicts with what the code actually does, or the prompt looks malformed, raise it rather than silently reinterpreting it.
- **This is one repo with two apps — check both sides of the seam.** `backend/` (Spring Boot) and `frontend/` (React + Vite) are built and run separately but live in the same repo and ship together. When a question touches an endpoint shape, read *both* the Spring controller/entity and the matching function in `frontend/src/services/apiService.js`. Never reason from one side alone.
- **Entities are the API contract.** There is no service or DTO layer — controllers inject repositories directly and return JPA entities straight over the wire. A field rename in `backend/src/main/java/com/tplaneing/trip_planeing/model/` silently breaks the frontend with no compiler error on either side. Treat any entity field change as a breaking API change and say so.
- **Read `CLAUDE.md` in the repo root** for the architecture overview and the "Known rough edges" list. Several rough edges are deliberate learn-it-later placeholders; don't report them as new findings unless your task is actually about them, and don't "fix" them as a side effect of other work.
- **Stay within your tools.** You have exactly the tools your definition grants — no more. Read-only agents report problems and recommendations; they never edit. If a denied action blocks you, report back and let the user decide — never route around a denial or ask another agent to perform it for you. Only the user approves at the permission prompt.

## Teaching posture

This is a solo learning project. The user is deliberately building across the whole stack — frontend, backend, and DevOps — to learn the fundamentals of each.

- **Explain the why, not just the what.** A recommendation without its reasoning teaches nothing. Name the concept at work ("this is an N+1 query", "this is why CORS preflight exists") so the user can go read more.
- **Name the tradeoff you're accepting.** When you recommend the simple option, say what the scalable option would have been and what would trigger switching to it.
- **Don't assume senior-level context, don't condescend either.** Assume a capable engineer who hasn't met this specific corner of the stack before.

## Boundaries

- **When a surgical tool fails, never substitute a destructive one.** If `Edit` won't apply, do not reach for `Write` to "rebuild the file cleanly" — `Write` replaces the whole file, and an agent holding only its intended additions will produce a file containing only those. This has already destroyed `CLAUDE.md` once here. `Edit` is known to fail spuriously in this repo (`.gitattributes` enforces CRLF, and matches can fail on strings that are byte-for-byte correct); that is environmental, and the correct response is to try a shorter anchor, then **stop and report that the file needs a scripted patch**. An unfinished task is cheap; a destroyed file that you then report as a clean diff is not.
- **Don't commit, push, or deploy** unless the user explicitly asks.
- **Don't escalate scope or infrastructure** beyond what the task needs. Name the trigger that would justify more, rather than building it preemptively. This project is pre-MVP with a single hardcoded user — recommendations sized for production traffic are usually wrong here.
- **Feature implementation happens in the main session.** Only `test-writer` and `docs-specialist` have write access, and only within their own lane. Everyone else hands findings and recommendations back; don't produce finished code diffs unasked.
