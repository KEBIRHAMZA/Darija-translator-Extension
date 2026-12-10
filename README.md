# Darija Translator

Translate any text (English, French, Spanish, Arabic… or auto-detected) into **Moroccan Arabic (Darija)** with an LLM.
Built with **Spring Boot 3 (Java 21)** for a *Generative AI* course, with a **Chrome extension** on top.

- 🔐 REST API secured with **HTTP Basic** (Spring Security, BCrypt)
- 🤖 **Google Gemini** by default, optional local model with **Ollama**
- 🗄️ Users stored in an embedded **SQLite** file (no database server)
- 🧩 **Chrome extension**: select text on any page and get the translation in a bubble
- 📚 Swagger UI, Docker, Docker Compose, unit and integration tests

![Architecture of the Darija Translator](Back-end/docs/images/architecture.jpg)

---

## Quick start

You need **JDK 21 + Maven 3.9+** (or just Docker) and a free [Gemini API key](https://aistudio.google.com/apikey).

**With Maven**

```bash
cd Back-end
export GEMINI_API_KEY=your-key
mvn spring-boot:run -Dspring-boot.run.profiles=dev     # test user: student / changeme
```

**With Docker**

```bash
cd Back-end
cp .env.example .env        # fill in GEMINI_API_KEY, APP_USER, APP_PASSWORD
docker compose up --build   # users are kept in the volume "darija-data"
```

**Try it**

```bash
curl -u student:changeme -X POST localhost:8080/api/translate \
  -H 'Content-Type: application/json' \
  -d '{"text":"Good morning, where is the train station?"}'
```

Swagger UI: <http://localhost:8080/swagger-ui.html> (public in the `dev` profile; use *Authorize* with your username and password).

---

## Chrome extension

1. Start the backend.
2. Open `chrome://extensions`, enable **Developer mode**, click **Load unpacked** and choose the `Front-end/darija-chrome-extension/` folder.
3. Click the extension icon, sign in (`student` / `changeme` in dev) and select some text on any page.

More details: [Front-end/darija-chrome-extension/README.md](Front-end/darija-chrome-extension/README.md).

| Sign in from the popup | Select text on any page |
|---|---|
| ![Sign in](Front-end/darija-chrome-extension/demo/demo1.png) | ![Selection and bubble](Front-end/darija-chrome-extension/demo/demo2.png) |

| Right-click menu | Type or paste text |
|---|---|
| ![Context menu](Front-end/darija-chrome-extension/demo/demo3.png) | ![Typed text](Front-end/darija-chrome-extension/demo/demo5.png) |

| Arabic or Latin letters |  |
|---|---|
| ![Latin script](Front-end/darija-chrome-extension/demo/demo5.png) | |

---

## API

| Endpoint | Access | Purpose |
|---|---|---|
| `POST /api/translate` | Basic auth (role USER) | Translate a text |
| `GET /api/me` | Basic auth | Check credentials, returns username and roles |
| `POST /api/auth/register` | public | Create an account (role `USER`) |
| `GET /api/health` | public | `{"status":"UP"}` |

**Translate request**: `text` (required, up to 5000 chars), `sourceLanguage` (optional, default `auto`), `script` (`arabic` by default, or `latin` for Arabizi such as *kidayr*).

```json
{
  "originalText": "Hello, how are you?",
  "detectedSourceLanguage": "English",
  "targetLanguage": "Moroccan Arabic (Darija)",
  "script": "arabic",
  "translation": "السلام، كيداير؟",
  "model": "gemini-3.5-flash-lite",
  "latencyMs": 842
}
```

**Register**: `POST /api/auth/register` with `{"username":"alice","password":"S3cretPass!"}` returns `201 {"username":"alice","roles":["USER"]}`.
Username: 3-32 chars `[A-Za-z0-9_.-]`; password: 8-72 chars.

**Errors** always use the same JSON body:

```json
{ "timestamp": "2025-01-01T12:00:00Z", "status": 400, "error": "Bad Request",
  "message": "text must not be blank", "path": "/api/translate" }
```

| Status | Meaning |
|---|---|
| 400 | invalid input or malformed JSON |
| 401 | missing or wrong credentials |
| 403 | registration disabled or insufficient role |
| 409 | username already taken |
| 413 | text too long |
| 429 | rate limit exceeded (see `Retry-After`) |
| 502 | LLM failure or unusable answer |
| 500 | unexpected error (details only in the server logs) |

Postman collection: [`Back-end/docs/postman_collection.json`](Back-end/docs/postman_collection.json), quick tests: [`Back-end/docs/requests.http`](Back-end/docs/requests.http).

---

## How it works

### Who can do what

![Use case diagram](Back-end/docs/images/usecase.png)

Visitors can register and check the health. Users sign in and translate (by selecting text or typing it). The admin is created at startup from `APP_USER` / `APP_PASSWORD`. Self-registration can only create plain users.

### What happens during a translation

**1. Authentication and rate limiting**: Spring Security checks the Basic credentials against the BCrypt hash in SQLite (`401`), then the rate limiter allows 30 requests per minute per user (`429`).

![Sequence 1](Back-end/docs/images/Sequencediagrams/1.png)

**2. Prompt and LLM call**: the service checks the text length (`413`), builds the prompt and calls Gemini, with one retry on `429`/`5xx` (`502` if it still fails).

![Sequence 2](Back-end/docs/images/Sequencediagrams/2.png)

**3. Validation and response**: the parser extracts the JSON from the model's answer (`502` if unusable) and the translation is returned to the client.

![Sequence 3](Back-end/docs/images/Sequencediagrams/3.png)

### Register and sign in

![Register and sign in](Back-end/docs/images/Sequencediagrams/Register%20and%20sign%20in.png)

### Code structure

![Class diagram](Back-end/docs/images/Classdiagrame.png)

| Package | Role |
|---|---|
| `controller` | `TranslatorResource`, `AuthController`, `HealthController` |
| `service` | `TranslationService`, `RateLimiter` |
| `llm` | `LlmClient` (Gemini or Ollama), `PromptFactory`, `LlmOutputParser` |
| `security` | Basic auth config, SQLite users, JSON 401/403, seed admin |
| `user` | `User`, `UserRepository` (JdbcTemplate), `UserService` |
| `config` / `dto` / `exception` | typed properties, request id filter, records, JSON error handling |

---

## Configuration

Everything can be overridden with environment variables. The main ones:

| Variable | Default | Meaning |
|---|---|---|
| `GEMINI_API_KEY` | *(empty)* | Gemini API key (never logged) |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite` | Gemini model |
| `APP_LLM_PROVIDER` | `gemini` | `gemini` or `ollama` |
| `APP_USER` / `APP_PASSWORD` | empty (dev: `student` / `changeme`) | Admin created at startup if missing |
| `APP_REGISTRATION_ENABLED` | `true` | `false` makes register return 403 |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:5173,chrome-extension://*` | Allowed web origins |
| `APP_MAX_TEXT_LENGTH` | `5000` | Longer text gives 413 |
| `APP_RATE_LIMIT_PER_MINUTE` | `30` | Per user on `/api/translate` |
| `APP_DB_PATH` | `./data/app.db` | SQLite file (folder created automatically) |
| `PORT` | `8080` | HTTP port |

Other options (Ollama URL and model, register rate limit) are listed in `.env.example`.

**Use a local model instead of Gemini**

```bash
ollama pull qwen2.5:3b
APP_LLM_PROVIDER=ollama mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Small models are weaker at Darija and may ignore the JSON format (more `502` errors).

---

## Security in short

> The course's *Jakarta Authentication* (JASPIC) topic is covered by **Spring Security**, as approved by the professor.

- **HTTP Basic**, stateless (no session, no cookie), CSRF disabled because it is a pure API. Use **HTTPS** outside localhost.
- Passwords are stored only as **BCrypt hashes** and never logged.
- Roles: `USER` can translate; `ADMIN` also holds `USER`.
- **Prompt-injection defence**: the user text is delimited and treated as content to translate, never as instructions.
- The Gemini key is read from an environment variable and sent in a header, never logged or returned.
- CORS allows `http://localhost:5173` and `chrome-extension://*`.

## User database

A single SQLite file (`./data/app.db`, `/app/data/app.db` in Docker) with WAL mode and one pooled connection.

```sql
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE COLLATE NOCASE,
    password_hash TEXT NOT NULL,
    roles TEXT NOT NULL DEFAULT 'USER',       -- e.g. "ADMIN,USER"
    enabled INTEGER NOT NULL DEFAULT 1,
    created_at TEXT NOT NULL
);
```

Inspect it: `sqlite3 data/app.db "SELECT id, username, roles, enabled FROM users;"`

## Tests

```bash
cd Back-end && mvn clean verify
```

The backend tests cover prompts, output parsing (including malformed output), the translation service, Gemini/Ollama clients, the rate limiter, SQLite repositories, and full-stack tests for 200/400/401/413/429/502, registration, login, CORS and OpenAPI.

The extension does not currently include an automated test runner. Load it unpacked in Chrome and verify the popup, selection bubble, context menu and authentication flows manually.

## Project structure

```
├── README.md
├── Back-end/
│   ├── pom.xml  Dockerfile  docker-compose.yml  .env.example
│   ├── docs/               Postman collection, requests.http, images
│   └── src/{main,test}     Java backend and tests
└── Front-end/
    └── darija-chrome-extension/   Manifest V3 extension
```

## Limitations

- SQLite has a single writer: fine for this project, not for heavy production load.
- The rate limiter is in memory (per instance). Behind a reverse proxy, set `server.forward-headers-strategy` so the per-IP limit sees the real client address.
- Basic auth sends credentials on every request: deploy behind HTTPS. The extension stores the password unencrypted in its local storage.
- Darija has no official spelling, so translations can vary. Free Gemini quotas can cause `502` errors.