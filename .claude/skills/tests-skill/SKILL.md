---
name: tests-skill
description: Use when writing or planning tests for trip-planeing. Propose the test list and get agreement before writing the batch. Only test new behavior, name tests by what they verify, and don't over-engineer — skip cases that wouldn't break the app.
version: 1.0.0
---

# Tests Skill

Principles for writing tests in trip-planeing.

> **Note on provenance:** this file is seeded from an audit of the repository as it stands, not yet from accumulated session pushback. The sibling skill in the user's other projects grows a "Real session example" note under each principle as real corrections happen — do the same here.

## The Baseline (read this first)

Be honest about where testing stands, because it changes what "the tests pass" means:

- The backend has **exactly one test**: `TripPlaneingApplicationTests.contextLoads()`, a `@SpringBootTest` smoke test. There is no existing test convention to match and no mocking scaffolding — you are establishing the pattern.
- `contextLoads()` loads the full application context, which means it **requires a running Postgres** (`docker compose up -d`). A failure there is usually an environment problem, not a code defect. Check before diagnosing.
- `spring-boot-starter-test` is already on the classpath: JUnit 5, Mockito, AssertJ, and `MockMvc` are available with no new dependencies.
- **The frontend has no test runner at all.** `npm run lint` and `npm run build` are the only checks. Adding Vitest + Testing Library is a real decision with real cost — propose it, don't install it unilaterally.

## Core Principles

### 1. Propose The List Before Writing The Batch

Before adding tests, briefly list:
- What each test verifies (input → expected behavior).
- Which code path it exercises.
- Why it's needed, and what would break in production without it.

The user may cut the list to essentials. Welcome that.

If you can't explain in one sentence what each test catches that the others don't, you have too many tests.

### 2. Test New Behavior Only

Only test the code paths the new feature added.

**Skip:**
- "Did I break the old behavior?" — that's what running the existing suite is for, not what new tests are for.
- Trivial null-checks and early returns that wouldn't break the app if they regressed.
- Framework behavior: that `JpaRepository.save` persists, that Jackson serializes a public getter, that `@GeneratedValue` produces an id. Those are Spring's tests, not yours.
- Hand-written getters and setters. They're boilerplate here because there's no Lombok; they are not behavior.

### 3. Don't Over-Engineer Tests

If a code path is trivially correct and a bug there wouldn't break the app, skip it.

Test the things that, if broken, cause **real user-visible failures**:
- **Response shape and status codes** — the wire contract (see principle 4).
- **Persistence** — the data actually written.
- **Round-tripping through layers** — write → read returns the same value.
- **Auth and ownership** — who can see and change what.
- **Query construction** — the filter or derived query actually sent to the database.

Don't test:
- Every combination of optional parameters — pick the representative case.
- Silent-fallback paths for malformed optional input. If the design says "unknown category → empty results", that's the same code path as the normal filter and is already exercised.
- That a method returns null when input is null, where null is a designed-in no-op.

### 4. The Wire Contract Is The Highest-Value Thing To Test Here

This project has no DTO layer — controllers return JPA entities directly, so entity field names **are** the API contract, and a rename breaks the frontend with no compile error and no existing test to catch it.

That makes `MockMvc` controller tests with the repository mocked the highest-leverage tests in this codebase. A test that asserts the JSON body contains `title`, `content`, `category`, and `createdAt` is not boilerplate — it's the only automated thing standing between a refactor and a silently broken UI.

Prefer asserting the serialized JSON over asserting the returned Java object, because JSON is what the frontend actually consumes.

### 5. Owner Scoping Is The Most Important Test To Write — Once It Exists

`Notes` and `Category` currently have no owner column, and `getNotes()` is a bare `findAll()`. The moment an owner relation lands (roadmap item 1), the single most valuable test in the suite is: **user A cannot read, update, or delete user B's notes.**

That is a real security boundary, so principle 2's "frontend validates" reasoning does not apply. Write it per verb — a `GET` that filters correctly but a `DELETE` that doesn't check ownership is still a data-loss bug.

Flag this as soon as owner-scoping code appears, even if the task didn't ask for tests.

### 6. Name Tests By What They Verify

Test method names should describe method, condition, and expected outcome.

Format: `test<Method>_<Condition>_<ExpectedOutcome>`

Good: `testUpdateNote_whenIdNotFound_returns404`
Bad: `testUpdate` / `testNote1` / `testNotebookFeature`

A reader should know what the test catches without opening the body.

### 7. Don't Write Tests That Enshrine Current Bugs

The repo has known rough edges listed in `CLAUDE.md`. Some current behavior is wrong, not intended:

- `delNote` on a nonexistent id throws from `deleteById` rather than returning 404, while `updateNote` correctly returns 404 for the same condition.
- `NotebookController` mixes bare returns with `ResponseEntity`.

A test that asserts the current thrown exception as though it were the contract makes the bug permanent and harder to fix. If you notice the intended behavior isn't implemented, **say so and stop** — don't encode the defect. Writing a test for the *intended* behavior that currently fails is sometimes right, but only with the user's agreement, since a red suite has a cost.

### 8. Extract Repeated Test Literals Once They're Reused

If a literal (a note title, an id, a category name) appears in more than one test, put it in a shared `TestConstants` class. If it appears once, leave it inline — the constant earns its place on reuse, not in anticipation.

No `TestConstants` exists yet. Create one when the second reuse appears, not before.

## Test Placement

- Backend tests live in `backend/src/test/java/com/tplaneing/trip_planeing/`, mirroring the main package structure (`controller/`, `repository/`).
- Put a new test in the **existing test file that owns the behavior**, rather than creating a file per feature.
- Controller tests mock the repository and drive the endpoint through `MockMvc`. Note that `SecurityConfig` is active, so a `@WebMvcTest` needs the security context handled deliberately — an unauthenticated request to a `permitAll` route behaves differently from one to an `authenticated` route.
- Prefer slice tests (`@WebMvcTest`) over full `@SpringBootTest` where possible — the full context needs a live Postgres, which makes tests slow and environment-dependent.

## Running Tests

```bash
cd backend
./mvnw test                                                    # all
./mvnw test -Dtest=NotebookControllerTests                     # one class
./mvnw test -Dtest=NotebookControllerTests#testGetNotes_returnsAll   # one method
```

Always report the actual output. Never claim a test passes without having run it.

## When To Pause And Ask

- About to add more than 2–3 tests for a single feature → list them and sanity-check first.
- A test needs significant new mocking scaffolding → often a signal the test is at the wrong layer.
- About to add a "validation" test → confirm the validation actually exists in code, not just in your head.
- About to add a test dependency or a frontend test runner → propose, don't install.

## See Also

- `implementation-skill/SKILL.md` for the implementation principles these tests support.
- `claude-school/SKILL.md` for the post-session learning export format.
- `CLAUDE.md` in the repo root for the known-rough-edges list.
