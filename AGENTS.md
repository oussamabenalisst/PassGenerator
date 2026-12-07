# AGENTS.md

## Project layout

Three independent modules under `C:\xampp\htdocs\prg\PassGenerator`:

- `backend/demo/` — Java 17 + Maven + Javalin HTTP server (port 7000). Serves static files from `frontend/dist/`. Connects to Oracle via JDBC.
- `desktop-launcher/` — JavaFX 17 desktop window with WebView loading `http://localhost:7000/`.
- `frontend/` — React 19 + TypeScript + Vite + Tailwind CSS v4. Built statically with `npm run build`.

## Required tooling

- JDK 17 (OpenJDK 17 does NOT include JavaFX — download JavaFX SDK 17.0.21 separately for desktop-launcher)
- Maven 3.8+
- Node.js 20 LTS + npm
- Oracle Database (Free 23ai or XE), listener on port 1521

## Environment file

Create `backend/demo/.env` (excluded from Git):

```
DB_HOST=localhost
DB_PORT=1521
DB_SERVICE_NAME=XEPDB1
DB_USERNAME=<your_oracle_user>
DB_PASSWORD=<your_oracle_password>
SERVER_PORT=7000
JWT_SECRET=<random_string>
JWT_EXPIRATION=60
```

The backend reads this via `dotenv-java` at startup. `DB_SERVICE_NAME` must match your Oracle service (verify with `lsnrctl status` or `SELECT name FROM v$services;`).

## Commands

**Backend:**
```
cd backend/demo
mvn clean package
java -cp target/user-records-backend-1.0-SNAPSHOT.jar y.App
```
Startup prints `Test de connexion à la base de données Oracle...` then success or error details.

**Frontend (dev):**
```
cd frontend
npm install
npm run dev
```

**Frontend (build — required before desktop app can load UI):**
```
cd frontend
npm run build
```

**Desktop launcher:**
```
cd desktop-launcher
mvn clean package
java --module-path "C:\javafx-sdk-17.0.21\lib" --add-modules javafx.controls,javafx.web -cp target/desktop-launcher-1.0-SNAPSHOT.jar y.DesktopLauncher
```

## Order matters

1. Build frontend (`npm run build`) → generates `frontend/dist/`
2. Build backend (`mvn clean package`) → JAR embeds deps via maven-shade-plugin
3. Run backend → serves `frontend/dist/` on port 7000
4. Run desktop-launcher → loads `http://localhost:7000/`

If you skip step 1, the backend shows "L'interface frontend n'est pas construite".

## Key source files

- `backend/demo/src/main/java/y/App.java` — Javalin entrypoint, static file server, calls `DatabaseConnection.testConnection()` on start
- `backend/demo/src/main/java/y/utils/DatabaseConnection.java` — Oracle JDBC connection, loads `.env` via Dotenv
- `backend/demo/src/main/java/y/controllers/ApiController.java` — route registration (`/api/hello`, `/api/registerAdmin`)
- `backend/demo/src/main/java/y/controllers/HelloController.java` — `hello()` and `registerAdmin()` (BCrypt password hash, saves to Oracle `users` table)
- `backend/demo/src/main/java/y/model/User.java` — user entity
- `backend/demo/src/main/java/y/repository/UserRepository.java` — JDBC queries against `users` and `roles` tables
- `backend/database/PassGenerator.sql` — Oracle schema (run this first in SQL Developer/DBeaver)
- `frontend/src/App.tsx` — login/register UI (SHA-256 password hash, localStorage only — not connected to backend API)
- `frontend/vite.config.ts` — Vite with `@tailwindcss/vite` plugin
- `frontend/src/App.css` — `@import "tailwindcss"`

## Notes

- Tailwind CSS v4 is used via Vite plugin, not PostCSS. Do not add `tailwind.config.js`.
- Backend JAR is a shaded (uber) JAR — all dependencies bundled. Do not add external classpath jars manually.
- JavaFX is NOT in OpenJDK 17. The `--module-path` flag with JavaFX SDK lib is mandatory for desktop-launcher.
- `App.java` serves frontend static files from `../../frontend/dist` relative to `backend/demo/`.
- No CI, no pre-commit, no AGENTS.md existed before this file.
- Documentation is in French (`README.md`, `fix.md`).
