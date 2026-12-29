# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

"Trip Planeing" — a suite of web applets for planning a vacation. Solo learning project; the goal is hands-on practice across frontend, backend, and (eventually) DevOps, so prefer explaining the reasoning behind a change over just making it.

Only the **Notebook** applet is complete. Per the README, the roadmap in priority order is: (1) Google OAuth login, (2) an AI applet that turns stored notes into a trip itinerary, (3) hosting on a homeserver or AWS.

## Repository layout

Monorepo with two independently built apps plus root-level orchestration:

- `backend/` — Spring Boot 3.5.0 REST API, Java 24, Maven wrapper
- `frontend/` — React 19 + Vite 6 SPA
- `docker-compose.yaml` — all three services (Postgres 15, backend, frontend), built from `backend/Dockerfile` and `frontend/Dockerfile`
- `.github/workflows/` — CI. `frontend.yml` runs lint and build; `backend.yml` runs the full test suite against a Postgres service container. Both fire on PRs targeting `main` (no path filter, so a required check can never fail to start) and on pushes to `main` (path-filtered per stack, and uploading the build as an artifact)

## Commands

Run backend and frontend from their own directories — there is no root-level build.

**Whole stack** — frontend on :5173, backend on :8080, Postgres on :5432:
```bash
docker compose up --build -d   # first run, or after any code change
docker compose up -d           # subsequent runs
docker compose down            # stop; add -v to also wipe the database volume
```

**Database only** — for running the apps on the host instead. The backend fails to boot without it:
```bash
docker compose up -d postgres
```

Credentials come from a gitignored `.env` (template: `.env.example`). `application.properties` uses `${VAR:default}` placeholders, so host runs fall back to `localhost` while Compose injects the `postgres` service name.

**Backend** (`cd backend`, use `mvnw.cmd` on Windows cmd/PowerShell):
```bash
./mvnw spring-boot:run                      # serves on :8080
./mvnw test
./mvnw test -Dtest=NotebookControllerTests                 # single class (no DB needed)
./mvnw test -Dtest=NotebookControllerTests#testGetNotes_returnsEntityFieldNamesInJson   # single method
./mvnw clean package
```

**Frontend** (`cd frontend`):
```bash
npm run dev      # serves on :5173
npm run build
npm run lint
```

There is no frontend test runner configured. The backend has six tests: five `@WebMvcTest` controller slice tests that mock the repository and need no database, plus the original `contextLoads`, which is a full `@SpringBootTest` and does require a live Postgres. `mvnw package` runs the whole suite, so CI needs the service container.

## Architecture

**Request path:** React page → `frontend/src/services/apiService.js` (axios) → Spring `@RestController` → Spring Data `JpaRepository` → Postgres.

There is no service layer and no DTO layer. Controllers inject repositories directly and return JPA entities straight over the wire, so **entity field names are the API contract** — renaming a field in `model/Notes.java` silently breaks `apiService.js`. Schema is managed by Hibernate (`ddl-auto=update`), not migrations.

**Auth** is HTTP Basic. `security/CustomUserDetailsService.java` returns a single hardcoded `testuser`/`password` user with a `{noop}` password; there is no user table. Credentials are passed as an explicit `{ username, password }` argument into every `apiService.js` function, and `NotesApplet.jsx` hardcodes that object at each call site. Replacing this is roadmap item 1, and it touches: `CustomUserDetailsService`, `SecurityConfig`, every function in `apiService.js`, and every call site in `NotesApplet.jsx`.

**Data is not scoped to a user.** `Notes` and `Category` have no owner column, and `getNotes()` is a bare `findAll()` — all notes are one shared global list. Adding login requires an owner relation and repository queries filtered by it, not just an authentication mechanism.

**Categories are seeded server-side, not half-dynamic.** `config/CategorySeedConfig.java` has a `CommandLineRunner` bean that seeds `Activities, Food, Hotels, Transportation`, guarded by `categoryRepository.count() == 0`, so it is idempotent across restarts and runs after Hibernate's DDL. That runner is load-bearing: `NotesApplet.jsx` seeds `categories` state with a hardcoded array but then overwrites it from `GET /category` unconditionally with no fallback, so an empty `Category` table would leave the dropdown empty. `CategoryController` exposes `POST /category`, but `apiService.js` has no `postCategory` function, so a user cannot create a category through the UI. `Category` is a flat entity with a single `content` string and no relation to `Notes` — a note's `category` is just an unvalidated string.

## Known rough edges

These are real and currently unfixed. Don't treat them as intentional, but confirm before fixing — several are deliberate "learn it later" placeholders.

- **CORS allowed origin has a trailing slash.** `SecurityConfig.java` sets the origin to `http://localhost:5173/`, but browsers send `Origin: http://localhost:5173` with no trailing slash, so this likely never matches. If the frontend hits unexplained CORS failures, start here.
- **Most endpoints are public.** `SecurityConfig` only requires auth for `POST /notes`, `POST /category`, and `/hello` (which doesn't exist). `GET`, `PUT`, and `DELETE` on `/notes` fall through to `anyRequest().permitAll()` — anyone can read or delete every note.
- **Tailwind is wired up, but the project's own CSS outranks it.** `@tailwindcss/vite` is in `vite.config.js` and `index.css` starts with `@import "tailwindcss"`, and utilities do compile (verified in the built CSS). But `index.css` and `NotesApplet.css` are **unlayered**, while Tailwind puts everything in `@layer utilities` — and unlayered author CSS wins over layered author CSS regardless of specificity. Three rules in particular defeat utilities app-wide: `NotesApplet.css`'s `* { margin: 0; padding: 0 }` (kills every spacing utility), its `html { font-size: 62.5% }` (rescales every rem-based utility), and its `.container` (a 75rem shadowed box that collides by name with Tailwind's `container`, which `HomePage.jsx` uses). `index.css`'s `h1`, `a`, and `button` element rules likewise beat `text-3xl`, `text-white`, and the button utilities. Fix by wrapping `index.css` in `@layer base` and scoping `NotesApplet.css`'s global rules under `.notes-body`.
- **`ReminderApplet.jsx` is unfinished and will crash if rendered.** It calls `setRminders` and `setcurrentReminder` (neither exists), references an undefined `searchTerm`, and uses `class=` instead of `className=`. It is deliberately not routed in `App.jsx`. It is also excluded from ESLint in `eslint.config.js`, so `npm run lint` exits 0 and can gate CI — remove that exclusion when the applet is finished.
- **Unused dependencies:** `jjwt` 0.9.1 (no JWT code exists; 0.9.1 is also long-obsolete and needs `javax.xml.bind` on modern JDKs) and H2 (the console is enabled but the datasource points to Postgres).
- **`Notes.createdAt` is a `String`,** set client-side from `new Date().toLocaleString()`. It is not sortable or queryable as a date.
- `apiService.js` sets an axios `baseURL` and *also* passes the full absolute URL to each call. Harmless but redundant.
- Setters on both entities are named `setID`, not `setId`, which breaks Java bean conventions.
- **`NotesApplet.jsx` adds `notes-body` to `document.body` with no cleanup.** The mount effect calls `document.body.classList.add('notes-body')` and returns no cleanup function, so the yellow background persists on `<body>` after navigating away from `/notebook`.
- **`frontend/src/App.css` is imported nowhere.** Only `main.jsx` (`index.css`) and `NotesApplet.jsx` (`NotesApplet.css`) import a stylesheet. It is dead boilerplate whose `#root` rules misleadingly look like they style `HomePage.jsx`.

## Conventions

- Credentials are currently committed in plaintext in `application.properties` and `docker-compose.yaml`. Moving these to environment variables is an explicit planned step — don't quietly add new hardcoded secrets in the meantime.
- Backend packages are grouped by layer (`controller`, `model`, `repository`, `security`) under `com.tplaneing.trip_planeing`.
- Frontend applets are one self-contained component per file in `src/pages/`, registered as a route in `App.jsx`, with an optional sibling `.css` file.
