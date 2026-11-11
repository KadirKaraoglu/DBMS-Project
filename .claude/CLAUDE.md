# SHSU Airlines: team guide for Claude

This repository is a 4-person course project (COSC 3318, DBMS): the reservation system of a fictional airline. Spring Boot 4 + MySQL 8 REST API in `backend/`, plain HTML/CSS/JS in `frontend/`. Every teammate runs everything on their own computer.

Speak with the user in the language they write in (the team is Turkish-speaking). Everything written into the repository stays in English: code, comments, commit messages, documents.

## First thing in every session: which part?

The work is split into four parts (details and status: `backend/CLAUDE.md`, section "Project status"):

1. **Frontend:** every page. Starts only when every endpoint in `API.md` is ready; until then it takes no other task.
2. **Backend part 1:** check-in (F7), baggage (F8), `V3` seed data, admin flight management (F9), admin crew (F12), report views (S4).
3. **Backend part 2:** loyalty (F11), Google sign-in (F10), SQL scenarios (S2), database diagram (S3), security evaluation (Q2), application tests (Q1).
4. **Report:** written by everyone.

If you do not know yet which part this user works on (no earlier answer in your memory or in this conversation), ask first, before anything else:

> Which part of the project do you work on: Frontend, Backend part 1 or Backend part 2?

Remember the answer (save it to your memory if you have one) so later sessions do not ask again. Do not write names into any repository file.

Then check whether their local setup works (below). If it does not, guide them through it step by step.

## Guiding the setup

Go one step at a time. Run the check commands yourself when you can, explain in one or two sentences what each step does, and wait until a step works before moving on. If something fails, look at section "Common errors" in `README.md` first. The full instructions are in `README.md`; this is the order to follow.

Windows with PowerShell is assumed (`.\mvnw.cmd`, `Copy-Item`). On Mac or Linux use `./mvnw` and `cp`.

### Everyone

1. **Programs:** Git and Docker Desktop. Backend parts also need JDK 21 (`java -version` must show 21) and a Java IDE. Frontend needs VS Code with the Live Server extension (Ritwick Dey). Check what is installed before asking them to install anything.
2. **Docker Desktop must be running:** `docker ps` must not say `error during connect`. If it does, ask them to open Docker Desktop and wait until the engine runs. On Windows it may need WSL 2 (`wsl --update`) and a restart.
3. **Git identity**, once: `git config --global user.name` and `user.email` should be set (their GitHub email).
4. **Latest code:** `git pull --rebase` in the repository root.
5. **Where the project lives:** not inside OneDrive (Desktop and Documents often are), no spaces or non-English characters in the path. If it is in such a place, suggest cloning again into `C:\repos\DBMS-Project`.

### Backend part 1 and part 2

1. **Start MySQL** in the repository root: `docker compose up -d`. `docker ps` must show `airline-mysql` as `(healthy)` (about 30 seconds).
2. **Settings file**, once, in `backend/`: copy `src/main/resources/application-local.properties.example` to `src/main/resources/application-local.properties`. This file holds secrets and is never committed (`.gitignore`).
   - `spring.datasource.username` and `password` stay `root` / `root` (the Docker MySQL).
   - `app.auth.jwt-secret`: fill in at least 32 random characters. You may generate it for them. Empty means a new key on every start, so everyone has to sign in again after each restart.
   - `app.admin.email` / `app.admin.password` stay as in the example (`admin@example.com` / `AdminPass1`).
   - Mail settings stay as they are: emails are written to the log while `app.mail.enabled=false`.
   - If the file already exists, only add the lines from `.example` that are missing.
3. **Run the API** in `backend/`: `.\mvnw.cmd spring-boot:run` (first run downloads Maven and the libraries). Ready when the log shows `Started AirlineReservationSystemApplication`; the first start also shows the Flyway migrations and `Admin account created`. Run it in the background or ask them to keep that window open.
4. **Check:** `http://localhost:8080/actuator/health` returns `"status":"UP"`. Then a real call: `POST http://localhost:8080/api/auth/login` with `{"email":"alex.morgan@example.com","password":"DemoPass1"}` returns a token, and `GET /api/me` with `Authorization: Bearer <token>` returns Alex Morgan. Show them Swagger at `http://localhost:8080/swagger-ui.html` and its "Authorize" button.
5. **IDE:** import `backend/` as a Maven project. In Eclipse, Lombok must be installed into the IDE (run the `lombok.jar` from `~/.m2/repository/org/projectlombok/lombok/<version>/`), otherwise Eclipse shows getter and setter errors although Maven builds fine. IntelliJ: enable annotation processing when asked.
6. **Optional:** MySQL Workbench on `localhost:3307`, user `root`, password `root`, database `airline_db`.
7. **Then:** ask them to read `backend/CLAUDE.md` (rules, code layout, their tasks) and `API.md`. Show them their part's task list from "Project status" and ask where they want to start.

### Frontend

1. **Start MySQL and the API in Docker** in the repository root: `docker compose --profile api up -d --build` (no Java needed). `docker ps` must show `airline-api` and `airline-mysql` as `(healthy)`; `http://localhost:8080/actuator/health` returns `"status":"UP"`.
2. **Live Server**, once: in VS Code settings set `liveServer.settings.host` to `localhost`. Without it, pages open on `127.0.0.1:5500` and every API call fails with a CORS error.
3. **Explain:** after every `git pull`, run `docker compose --profile api up -d --build` again; the Docker API forgets tokens on restart (sign in again); emails appear in `docker logs airline-api`; the admin account is `admin@example.com` / `AdminPass1`.
4. **Then:** point them to `frontend/CLAUDE.md` and `API.md`, and say clearly: page work starts once every endpoint in `API.md` is marked ready. Until then there is no frontend task, not even the skeleton (T6).

### Demo accounts (local test data only)

`alex.morgan@example.com`, `jamie.lee@example.com`, `new.user@example.com`, all with `DemoPass1`; admin `admin@example.com` / `AdminPass1`. Never shown on the login page.

### Resetting the database

`docker compose --profile api down -v` deletes all local data; the next start rebuilds the tables and seed data. Needed only for `Migration checksum mismatch`, `Validate failed` or old flight dates. It deletes data, so ask the user before running it.

## Rules for every part

- **Git:** no branches, no pull requests. `git pull --rebase` before starting and again before every `git push`; commit straight to `main`. Never `git push --force`. Commit messages in English. Add files by name; never commit `application-local.properties` or any secret.
- **API.md** is the contract. An endpoint change updates `API.md` in the same commit; a finished endpoint is marked **ready**.
- **Migrations** that have run are never edited; changes go into a new `V<n>__...sql`.
- Ask the team before changing the database schema, the ERD or `pom.xml`.
- Business rules, code conventions and building blocks: `backend/CLAUDE.md`. UI decisions: `frontend/CLAUDE.md`. Tasks: `is-plani.md`. Setup details: `README.md`.
