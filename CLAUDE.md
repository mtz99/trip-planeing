# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

"Trip Planeing" — a suite of web applets for planning a vacation. Solo learning project; the goal is hands-on practice across frontend, backend, and (eventually) DevOps, so prefer explaining the reasoning behind a change over just making it.

Only the **Notebook** applet is complete. Per the README, the roadmap in priority order is: (1) Google OAuth login, (2) an AI applet that turns stored notes into a trip itinerary, (3) hosting on a homeserver or AWS.

## Repository layout

Monorepo with two independently built apps plus root-level orchestration:

- `backend/` — Spring Boot 3.5.0 REST API, Java 24, Maven wrapper
- `frontend/` — React 19 + Vite 6 SPA
- `docker-compose.yaml` — Postgres 15 only; the apps are not containerized yet

## Commands

Run backend and frontend from their own directories — there is no root-level build.

**Database** (start first; the backend fails to boot without it):
```bash
docker compose up -d
```

**Backend** (`cd backend`, use `mvnw.cmd` on Windows cmd/PowerShell):
```bash
./mvnw spring-boot:run                      # serves on :8080
./mvnw test
./mvnw test -Dtest=TripPlaneingApplicationTests           # single class
./mvnw test -Dtest=TripPlaneingApplicationTests#contextLoads   # single method
./mvnw clean package
```

**Frontend** (`cd frontend`):
```bash
npm run dev      # serves on :5173
npm run build
npm run lint
```

There is no frontend test runner configured. The only backend test is a `contextLoads` smoke test.

## Architecture

**Request path:** React page → `frontend/src/services/apiService.js` (axios) → Spring `@RestController` → Spring Data `JpaRepository` → Postgres.

There is no service layer and no DTO layer. Controllers inject repositories directly and return JPA entities straight over the wire, so **entity field names are the API contract** — renaming a field in `model/Notes.java` silently breaks `apiService.js`. Schema is managed by Hibernate (`ddl-auto=update`), not migrations.

**Auth** is HTTP Basic. `security/CustomUserDetailsService.java` returns a single hardcoded `testuser`/`password` user with a `{noop}` password; there is no user table. Credentials are passed as an explicit `{ username, password }` argument into every `apiService.js` function, and `NotesApplet.jsx` hardcodes that object at each call site. Replacing this is roadmap item 1, and it touches: `CustomUserDetailsService`, `SecurityConfig`, every function in `apiService.js`, and every call site in `NotesApplet.jsx`.

**Data is not scoped to a user.** `Notes` and `Category` have no owner column, and `getNotes()` is a bare `findAll()` — all notes are one shared global list. Adding login requires an owner relation and repository queries filtered by it, not just an authentication mechanism.

**Categories are half-dynamic.** `NotesApplet.jsx` seeds `categories` state with a hardcoded array, then overwrites it from `GET /category`. `Category` is a flat entity with a single `content` string and no relation to `Notes` — a note's `category` is just an unvalidated string.

## Known rough edges

These are real and currently unfixed. Don't treat them as intentional, but confirm before fixing — several are deliberate "learn it later" placeholders.

- **CORS allowed origin has a trailing slash.** `SecurityConfig.java` sets the origin to `http://localhost:5173/`, but browsers send `Origin: http://localhost:5173` with no trailing slash, so this likely never matches. If the frontend hits unexplained CORS failures, start here.
- **Most endpoints are public.** `SecurityConfig` only requires auth for `POST /notes`, `POST /category`, and `/hello` (which doesn't exist). `GET`, `PUT`, and `DELETE` on `/notes` fall through to `anyRequest().permitAll()` — anyone can read or delete every note.
- **Tailwind is installed but not wired up.** It's in `package.json` devDependencies, but there's no `@tailwindcss/vite` plugin in `vite.config.js`, no PostCSS config, and no `@import "tailwindcss"` in `index.css`. The utility classes in `HomePage.jsx` are currently inert. `NotesApplet.css` is doing the real styling.
- **`init.sql` is an empty directory, not a file.** `docker-compose.yaml` bind-mounts `./init.sql`, but no such file is tracked in git, so Docker created a directory in its place and the init step never runs. Either commit a real `init.sql` or drop the volume line.
- **`backend/eslint.config.js` is a stray copy of the frontend config.** It imports React ESLint plugins and does not belong in the Java tree.
- **`ReminderApplet.jsx` is unfinished and will crash if rendered.** It calls `setRminders` and `setcurrentReminder` (neither exists), references an undefined `searchTerm`, and uses `class=` instead of `className=`. It is deliberately not routed in `App.jsx`.
- **`DELETE /notes/{id}` annotates one parameter with both `@RequestBody` and `@PathVariable`.** The `@RequestBody` is wrong and should be removed.
- **Unused dependencies:** `jjwt` 0.9.1 (no JWT code exists; 0.9.1 is also long-obsolete and needs `javax.xml.bind` on modern JDKs) and H2 (the console is enabled but the datasource points to Postgres).
- **`Notes.createdAt` is a `String`,** set client-side from `new Date().toLocaleString()`. It is not sortable or queryable as a date.
- `apiService.js` sets an axios `baseURL` and *also* passes the full absolute URL to each call. Harmless but redundant.
- Setters on both entities are named `setID`, not `setId`, which breaks Java bean conventions.

## Conventions

- Credentials are currently committed in plaintext in `application.properties` and `docker-compose.yaml`. Moving these to environment variables is an explicit planned step — don't quietly add new hardcoded secrets in the meantime.
- Backend packages are grouped by layer (`controller`, `model`, `repository`, `security`) under `com.tplaneing.trip_planeing`.
- Frontend applets are one self-contained component per file in `src/pages/`, registered as a route in `App.jsx`, with an optional sibling `.css` file.
