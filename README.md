# Airline Reservation System

A full airline booking system: flight search, seat selection, payment, check-in, a loyalty program and an admin panel. Built by a team of four for the Database Management Systems course (COSC 3318) at Sam Houston State University, Fall 2026.

![Home page with flight search](docs/screenshots/home.png)

**Tech stack:** Java 21, Spring Boot 4.1, Spring Security (JWT), MySQL 8, Flyway, HTML/CSS/JavaScript, Docker, GitHub Actions

## What it does

- **Customers** search one-way and round-trip flights, pick seats on a seat map, add bags and extra services, pay (simulated), check in, get a boarding pass, and cancel for a refund.
- **Admins** manage flights, crew, airports, routes, aircraft and reservations from a dashboard.

| Seat selection | Admin dashboard |
|---|---|
| ![Seat map](docs/screenshots/seat-map.png) | ![Admin dashboard](docs/screenshots/admin-dashboard.png) |

## Design decisions

- **Two people cannot book the same seat.** A unique key on flight, date and seat lets only one ticket through, even when two requests arrive together. The other customer is asked to pick another seat.
- **Unpaid bookings expire.** A booking holds its seats for 15 minutes. A scheduled job then cancels it and frees the seats.
- **The database schema is versioned.** Flyway creates all 25 tables, the test data and the report views, so every machine gets the same database.
- **The API is a written contract.** The frontend and backend were built separately against [`API.md`](API.md).

See also the [ER diagram](diagrams/erd.png), the [SQL scenarios](sql/scenarios) and the [project report](report/SHSU-Airlines-Project-Report.pdf).

## Team

Kadir Karaoğlu (team lead, architecture, backend), Eren Ünal, Esra Gürbüz, Yağmur Çelikkaya

---

# Setup guide

Everyone runs the project on their own computer with their own local database. The code comes from GitHub and the tables from the Flyway migrations, so everyone gets the same setup, but data is not shared: a record you add does not show up on your teammate's computer.

- **If you work on the frontend:** sections 1, 2, 3 and 4
- **If you work on the backend:** sections 1, 2, 3 and 5
- **Everyone:** section 6 when you hit an error, section 8 before you start writing code
- **With Claude Code:** after cloning (section 3), start `claude` in the `DBMS-Project` folder. It asks which part of the project you work on and walks you through the setup for that part.

## 1. Requirements

| Program | Frontend | Backend |
|---|---|---|
| [Git](https://git-scm.com/downloads) | Required | Required |
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | Required | Required |
| [VS Code](https://code.visualstudio.com/) with the Live Server extension | Required | - |
| JDK 21 or newer | - | Required |
| Eclipse or another Java IDE | - | Required |

The repository is public, so you can clone it without an invitation. You need write access only to push.

## 2. Where to run commands

All commands run in **PowerShell** (type "PowerShell" in the Start menu). What matters is the folder you run them in:

```
C:\repos\DBMS-Project\                  ← docker compose commands run here
├─ compose.yaml
├─ README.md
├─ frontend\                            ← open this folder in VS Code
└─ backend\                             ← Copy-Item and mvnw commands run here
   ├─ mvnw.cmd
   ├─ pom.xml
   └─ src\main\resources\
      ├─ application.properties
      ├─ application-local.properties.example
      └─ application-local.properties   ← created in 5.2, never committed
```

PowerShell shows the current folder at the start of the line, for example `PS C:\repos\DBMS-Project>`. Check it before you run a command.

On Mac or Linux the folder path is different (for example `~/repos`), and you use `cp` instead of `Copy-Item` and `./mvnw` instead of `.\mvnw.cmd`.

## 3. Get the project (everyone)

Open Docker Desktop and wait until the bottom left shows that the engine is running. Then run these in PowerShell, one after another:

```powershell
mkdir C:\repos
cd C:\repos
git clone https://github.com/KadirKaraoglu/DBMS-Project.git
cd DBMS-Project
```

- `mkdir` fails if the folder already exists; that is fine, carry on.
- `git clone` creates the `C:\repos\DBMS-Project` folder itself.
- The first time, it asks you to sign in to GitHub in the browser. Use the account that was invited.
- To be safe, avoid folders synced with OneDrive (the Desktop often is) and paths with spaces or non-English characters.

The prompt should now read `PS C:\repos\DBMS-Project>`.

## 4. If you work on the frontend

You do not need Java: both MySQL and the API run in Docker. You only work in the `frontend` folder in VS Code.

Read `frontend/CLAUDE.md` first. It lists every product decision that affects the UI and links to the approved screen mockups.

### 4.1 Start MySQL and the API

In the `C:\repos\DBMS-Project` folder:

```powershell
docker compose --profile api up -d --build
```

The first run downloads the images and builds the API, so it can take a while; later runs are faster. When the command finishes you can close the window; the containers keep running in the background.

### 4.2 Check that it works

```powershell
docker ps
```

The `airline-api` and `airline-mysql` rows should show `(healthy)`. This can take a few seconds; if you see `(health: starting)`, wait a bit and run it again.

Open these in the browser:

- http://localhost:8080/actuator/health should show `"status":"UP"`.
- http://localhost:8080/swagger-ui.html lists the API endpoints. The list fills up as the backend adds endpoints.

### 4.3 Set up VS Code and Live Server

You do this once, **do not skip it**: Live Server opens `127.0.0.1:5500` by default, but the API only accepts requests from `localhost:5500`. The browser treats these as different addresses, so without this setting every request fails with a CORS error.

1. In VS Code, open Extensions (`Ctrl+Shift+X`) and install **Live Server** (Ritwick Dey).
2. Use **File > Open Folder** to open `C:\repos\DBMS-Project\frontend`.
3. Open Settings (`Ctrl+,`), search for `liveServer.settings.host` and set it to `localhost`.

### 4.4 Open the pages

Right-click an HTML file and choose **Open with Live Server**, or press **Go Live** in the status bar at the bottom.

The browser's address bar should start with `http://localhost:5500/...`. The page reloads by itself when you save a file.

### 4.5 Call the API

The API address is `http://localhost:8080`. To test the connection, open the Console with `F12` on a page served by Live Server and run:

```js
fetch("http://localhost:8080/actuator/health").then(r => r.json()).then(console.log);
```

The output should show `status: "UP"`. Swagger shows which JSON each endpoint expects and returns. Frontend work starts once `API.md` marks every endpoint **ready** (see `frontend/CLAUDE.md`); do not invent API data.

### 4.6 Day to day

| When | Command (in `C:\repos\DBMS-Project`) |
|---|---|
| Starting in the morning (open Docker Desktop first) | `docker compose --profile api up -d` |
| After `git pull`, to update the API | `docker compose --profile api up -d --build` |
| When you are done (data is kept) | `docker compose --profile api down` |
| To see the API logs when it fails | `docker logs airline-api` |

## 5. If you work on the backend

Read `backend/CLAUDE.md` first. It lists the product rules the code must follow, how the code is organised and what is already built.

MySQL runs in Docker, the API runs on your computer.

### 5.1 Start MySQL

In the `C:\repos\DBMS-Project` folder:

```powershell
docker compose up -d
```

Then run `docker ps`. The `airline-mysql` row should show `(healthy)`; this can take about 30 seconds.

### 5.2 Create your settings file

You do this once:

```powershell
cd backend
Copy-Item src\main\resources\application-local.properties.example src\main\resources\application-local.properties
```

The prompt should read `PS C:\repos\DBMS-Project\backend>`. If the command succeeds it prints nothing.

`application.properties` comes from GitHub. Only `application-local.properties`, which holds the secrets, is in `.gitignore`, so everyone creates their own copy.

Then open your copy and type any random text of at least 32 characters after `app.auth.jwt-secret=`. If you made your copy before the sign-in feature existed, copy the new lines (JWT key, admin account, email) from the `.example` file into it.

### 5.3 Run the API

In the `backend` folder:

```powershell
.\mvnw.cmd spring-boot:run
```

- The first run downloads Maven and the libraries, so it can take a while.
- Flyway creates the tables on the first start.
- The API is ready when the log shows `Started AirlineReservationSystemApplication`.
- http://localhost:8080/actuator/health should show `"status":"UP"`.
- The window stays busy while the API runs; do not close it. Stop it with `Ctrl+C`, and open a new PowerShell for other commands.

### 5.4 Open it in the IDE

In Eclipse, use **File > Import > Maven > Existing Maven Projects** and select the `C:\repos\DBMS-Project\backend` folder.

### 5.5 Run the tests

In the `backend` folder (the tests also connect to the running MySQL, so 5.1 comes first):

```powershell
.\mvnw.cmd test
```

### 5.6 Day to day

| When | Command | Folder |
|---|---|---|
| Starting in the morning (open Docker Desktop first) | `docker compose up -d` | `C:\repos\DBMS-Project` |
| To run the API | `.\mvnw.cmd spring-boot:run` | `C:\repos\DBMS-Project\backend` |
| When you are done (data is kept) | `docker compose down` | `C:\repos\DBMS-Project` |

## 6. Common errors

| Error | Cause | Fix |
|---|---|---|
| `Repository not found` | Wrong repository address | Copy the address from section 3 |
| `no configuration file provided` | You are in the wrong folder | `cd C:\repos\DBMS-Project` |
| `error during connect` and `dockerDesktopLinuxEngine` | Docker Desktop is not running | Open Docker Desktop and try again when it is ready |
| `port is already allocated` | Another program uses port 8080 or 3307 | Close that program. Check with `docker ps` whether another container is running |
| `CORS` error in the browser Console | The page is open from an address other than `localhost:5500` | Do 4.3. If the address shows another port, close the other Live Server using 5500 |
| `ERR_CONNECTION_REFUSED` in the browser | The API is not running | Check with `docker ps`, then `docker logs airline-api` if needed |
| `Access denied for user '<your user name>'` | The settings file is missing | Do 5.2 |
| `Port 8080 was already in use` | The API is already running in Docker | `docker compose --profile api down`, then `docker compose up -d` |
| Flyway `Validate failed` | Your local database does not match the migrations on your branch | Reset the database as described in section 7 |

If you need to open your pages from `127.0.0.1` or another port, you can tell the API. The setting only applies to that PowerShell window:

```powershell
$env:APP_FRONTEND_URL = "http://127.0.0.1:5500"
docker compose --profile api up -d
```

## 7. Database

- From your computer: `localhost:3307`, user `root`, password `root`, database `airline_db`. You can connect with a program such as MySQL Workbench. The password is for local development only, and the port is closed to the network.
- From the command line: `docker exec -it airline-mysql mysql -uroot -proot airline_db`
- **Reset:** `docker compose --profile api down -v` **deletes all data** in your local database. On the next start Flyway recreates the tables.
- So that everyone sees the same test data, data is never added by hand; it goes into a migration file (such as `V2__seed_data.sql`).
- **Demo accounts** (all with the password `DemoPass1`, local test data only): `alex.morgan@example.com` (Gold member with past trips), `jamie.lee@example.com`, `new.user@example.com` (no passenger details). The test data also has 40 customer accounts with bookings, such as `maria.garcia@example.com` (users 1001-1040 in `V3`). Do not show them on the login page.
- **Admin account:** `admin@example.com` with the password `AdminPass1`. It is created when the API starts: from `compose.yaml` in Docker, from `application-local.properties` when you run the API yourself. Local demo only.
- **Test data dates:** flights run from 30 days before to 60 days after the day your database was created. If they look old, reset the database (below).

**Migration rules:**

- The schema lives in `backend/src/main/resources/db/migration`.
- A migration file that is on `main` is **never changed**. Changes go into a new file (`V2__...`, `V3__...`).
- If two people take the same number, whoever merges second raises their number.

## 8. Working with Git

To move fast, the team commits straight to `main`: no branches and no pull requests.

```powershell
# 1. Get the latest code before you start
git pull --rebase

# 2. Write the code, then look at what changed
git status

# 3. Add the changed files by name and commit (messages in English)
git add backend/src/main/java/com/dbmsproject/airline_reservation_system/...
git commit -m "Add flight search endpoint"

# 4. Get your teammates' latest commits, then push
git pull --rebase
git push
```

- If `git pull --rebase` stops with a conflict, fix the files it lists, then `git add <file>` and `git rebase --continue`. If you are unsure, ask the team before you push.
- Check `git status` and `git diff` often, and know what goes into each commit.
- Never use `git push --force`.
- Never commit `.env`, `application-local.properties`, passwords or API keys.
- The API contract is `API.md`. If you change an endpoint, update `API.md` in the same commit.

## 9. Secrets

Secrets such as the JWT key, the Gmail app password, the Google client ID and the admin account go into `application-local.properties` and never reach GitHub.

- When a new setting is added, its name goes into `application-local.properties.example` without a value, so everyone can see what is needed.
- Where possible, everyone gets their own test keys. A shared value is never posted in the group chat; share it privately.
- If a secret is committed by mistake, deleting it is not enough, because it stays in the history. Tell the team right away and change that key.

### Google sign-in (optional)

Without a client ID, `POST /api/auth/google` answers `409 GOOGLE_NOT_CONFIGURED` and everything else works. To turn it on:

1. In Google Cloud Console, create an OAuth client ID of type "Web application" with the authorized JavaScript origin `http://localhost:5500`.
2. Backend from the IDE: put it into `application-local.properties` as `app.google.client-id=...` and restart the API.
3. API in Docker: create a file named `.env` in the repository root with `GOOGLE_CLIENT_ID=...` (it is in `.gitignore`), then run `docker compose --profile api up -d --build` again.
4. The login page uses the same client ID for the Google button.
