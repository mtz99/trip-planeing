---
name: implementation-skill
description: Use when implementing new features or making changes in trip-planeing. Follow DRY, avoid pass-through methods and premature layers, keep the frontend/backend contract in lockstep, and treat entity field changes as breaking API changes. Consult the user before refactoring existing code or adding a new layer.
version: 1.0.0
---

# Implementation Skill

Principles for writing implementation code in trip-planeing.

> **Note on provenance:** this file is seeded from an audit of the repository as it stands, not yet from accumulated session pushback. The sibling skill in the user's other projects grows a "Real session example" note under each principle as real corrections happen — do the same here. When the user pushes back on an approach, add the example rather than leaving the principle abstract.

## Core Principles

### 1. Follow DRY

Avoid repeating logic that can live in a single place.

If two callers need slightly different versions of the same operation, consolidate into one helper that takes the variant as a parameter — don't write two near-identical functions.

Note the current duplication worth consolidating when touched: every function in `frontend/src/services/apiService.js` rebuilds an axios instance via `createAuthenticatedAxios`, and every call site in `NotesApplet.jsx` re-types the same hardcoded `{ username: 'testuser', password: 'password' }` literal. That literal repeated five times is the real cost — it's the blast radius of the coming auth change.

### 2. Avoid Pass-Through Methods And Premature Layers

Don't add a method or a layer that just forwards arguments without adding value (logging, mapping, validation, branching).

This project has **no service layer and no DTO layer** — controllers inject repositories directly and return entities. That is a deliberate MVP choice. Don't add either on general principle. Each has a specific trigger:

- **A service layer** earns its place when logic spans more than one repository, needs a transaction boundary, or would otherwise be duplicated across controllers.
- **A DTO layer** earns its place when the wire shape must diverge from the persisted shape — hiding a field, accepting a field the entity lacks, or versioning a response. Auth landing fires this trigger, because returning a `Notes` entity with an owner relation would serialize the owner graph.

Until a trigger fires, say so rather than building the layer. And when a task *does* seem to require a new layer or a refactor of working code: **stop and explain the proposed shape before writing it.** The user may have a different shape in mind, or may want an existing method extended instead.

### 3. Entity Field Changes Are Breaking API Changes

This is the rule most specific to this codebase, and the easiest to violate silently.

Controllers return JPA entities straight over the wire, so the field names in `backend/src/main/java/com/tplaneing/trip_planeing/model/` **are** the API contract. Rename `Notes.content` and `NotesApplet.jsx` breaks — with no compile error on either side, and no test to catch it.

Therefore:
- Any change under `model/` requires checking `frontend/src/services/apiService.js` and its call sites in the same change.
- The reverse holds too: a payload key the frontend starts sending that matches no entity field is silently dropped by Jackson. No error, just a missing value.
- Say "this is a breaking API change" out loud when proposing one, so the two-sided nature is deliberate rather than discovered.

### 4. Minimum Surface Change

Scope changes to what the feature requires. Don't:
- Refactor surrounding code that already works.
- Add error handling for impossible cases.
- "Future-proof" for hypothetical needs that haven't been requested.
- Add abstractions for a single concrete use case.

The repo has a standing list of known rough edges in `CLAUDE.md`. Fixing one while in the neighborhood for an unrelated reason is scope creep — note it and move on, unless the user asks.

For internal code, trust framework guarantees. Validate only at true system boundaries (user input, external APIs).

### 5. Backend Validation Is Light By Default

For user-driven inputs, the frontend is the primary validator. The backend should not redundantly re-validate unless there's a security or data-integrity reason.

**Prefer silent fallback over a hard error for optional inputs.** A note's `category` is currently an unvalidated free-text string that happens to match a `Category` row; an unknown category producing an empty filtered list is acceptable degradation, not a bug to guard against.

The rule: if a bad value can only cause "empty or unexpected results" — not a security or data-integrity problem — don't validate it on the backend.

**The exception, and it is important:** anything touching identity or ownership is a real security boundary and gets validated server-side, always. Once auth lands, the canonical user ID comes from the authenticated principal, never from a client-supplied field. "The frontend sends the right user id" is not a validation strategy.

### 6. Don't Build Indexes, Caches, Or Migration Tooling Until Needed

For MVP features, prefer the lightweight approach over the scalable one. Note the migration path in a comment — don't ship the heavier solution preemptively.

Concretely, for this project:
- Filtering notes client-side after a `findAll()` is fine at a handful of notes. The ladder up is derived query methods → `@Query` JPQL → `Specification`; take the lowest rung that solves the problem.
- `ddl-auto=update` is fine for solo local development. Flyway or Liquibase earns its place the moment there's an environment whose data you can't throw away — roadmap item 3.
- Don't add Redis, a read replica, or a second datastore. There is no scenario in this project that currently justifies any of them.

### 7. Match The Idiom Of The Side You're On

The two apps have genuinely different conventions; don't flatten them.

- **Backend:** field injection with `@Autowired`, constructor injection in `SecurityConfig`, hand-written getters and setters (no Lombok), layer-grouped packages (`controller`, `model`, `repository`, `security`). Match the file you're editing rather than importing a preferred style.
- **Frontend:** one self-contained component per file in `src/pages/`, routed in `App.jsx`, plain `useState`/`useEffect` with no state library, all backend access through `apiService.js` — components never call axios directly.

Match surrounding naming, comment density, and idiom. This codebase has a consistent voice; new code shouldn't announce itself.

### 8. Handle The Server Response, Not Just The Local Object

A recurring bug class in `NotesApplet.jsx`, worth stating as a rule:

- When a save returns a server object, put **the server's response** into state — not the local object you sent. Otherwise any server-side transformation (a generated id, a server timestamp, a normalized field) is invisible until a reload.
- `try/catch` around a **non-awaited** async call catches nothing. The promise rejects after the `catch` block is gone, the UI updates as though it succeeded, and the error surfaces as an unhandled rejection. Either `await` inside the `try`, or chain `.catch()`.

Optimistic updates are a legitimate pattern — but they need a rollback path on failure. "Optimistic with no rollback" is just a bug.

## Where To Look

| Concern | Location |
|---|---|
| Endpoints / HTTP shape | `backend/src/main/java/com/tplaneing/trip_planeing/controller/` |
| Entities (= the wire contract) | `backend/.../model/` |
| DB access | `backend/.../repository/` |
| Auth, CORS, authorization rules | `backend/.../security/SecurityConfig.java` |
| Hardcoded user | `backend/.../security/CustomUserDetailsService.java` |
| DB connection, JPA settings | `backend/src/main/resources/application.properties` |
| All backend calls from the UI | `frontend/src/services/apiService.js` |
| Applets (one per file) | `frontend/src/pages/` |
| Routes | `frontend/src/App.jsx` |
| Local Postgres | `docker-compose.yaml` |

## When To Pause And Ask

- The task requires refactoring code that already works.
- The task seems to require a new layer, or a new method whose responsibility overlaps an existing one.
- A change touches an entity field name — confirm the frontend side is in scope.
- A change touches `SecurityConfig` — authorization gaps are easy to introduce and hard to notice.
- You're about to add a dependency. This project has an unused `jjwt` and an unwired Tailwind already; it doesn't need a third.

## See Also

- `tests-skill/SKILL.md` for test principles these implementations support.
- `claude-school/SKILL.md` for the post-session learning export format.
- `CLAUDE.md` in the repo root for architecture and the known-rough-edges list.
