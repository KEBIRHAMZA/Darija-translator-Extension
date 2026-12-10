# Darija Translator: Chrome extension

Select text on any web page and get its **Moroccan Arabic (Darija)** translation in a small bubble.
It is a Manifest V3 extension that talks to the Spring Boot backend in this repository.

## Install (developer mode)

1. Start the backend (`mvn spring-boot:run -Dspring-boot.run.profiles=dev`, with `GEMINI_API_KEY` set).
2. Open `chrome://extensions`, switch on **Developer mode**, click **Load unpacked** and choose this `chrome-extension/` folder.
3. Click the extension icon, keep `http://localhost:8080`, enter your username and password (dev profile: `student` / `changeme`)
   and press **Sign in**. No account yet? Press **Create account**.
4. Select some text on any page, and the translation appears under the selection after a short pause.

## Usage

| Action | Result |
|---|---|
| Select text (mouse or Shift+arrows) | Automatic translation bubble (can be switched off in the popup) |
| Open the popup, type or paste text, press **Translate** (or Ctrl/⌘+Enter) | Translation shown in the popup with Copy and a script toggle; the draft is kept if you close the popup |
| Right-click selection → *Translate “…” to Darija* | Translate on demand, also when automatic mode is off |
| **Copy** in the bubble | Copies the translation |
| **Latin / عربية** in the bubble | Re-translates in the other script (Arabic letters or Arabizi) |
| `Esc` or click elsewhere | Closes the bubble |

Popup settings: automatic translation on/off, script (Arabic letters or Latin letters), source language (auto-detect by default),
backend URL and credentials.

## How it works

```
page ── selection ──▶ content.js (bubble, Shadow DOM) ──message──▶ background.js (service worker) ──HTTP Basic──▶ POST /api/translate
```

- Only the service worker calls the backend, so **page scripts never see your credentials**.
- Selections shorter than 2 characters, without letters (only digits or symbols), inside password fields, or longer than 5000
  characters (the backend limit) are not sent. Selections are debounced (350 ms) and identical requests are cached to stay under the
  backend rate limit (30 requests/min per user).
- Errors are explained in the bubble (wrong credentials, rate limit with the retry delay, backend unreachable, LLM unavailable).

## Backend configuration

The default `APP_CORS_ALLOWED_ORIGINS` already contains `chrome-extension://*`, and `http://localhost:8080` is a host permission
of the extension. For another server (HTTPS recommended), type its URL in the popup: Chrome asks once for permission to reach it.
Pass an explicit origin pattern (`chrome-extension://<your-extension-id>`) in `APP_CORS_ALLOWED_ORIGINS` if you want to be strict.

## Tests

```bash
cd chrome-extension && npm install && npm test
```

23 tests with Node's built-in runner: the popup in jsdom (typed text, limits, Ctrl+Enter, script toggle, copy, errors, draft), the service worker against a mocked `chrome` API and `fetch` (Basic auth incl. UTF-8
passwords, error messages, cache, register) and the content script in jsdom (bubble, RTL/LTR, toggle, HTML-injection safety,
auto-translate off, Esc/outside click, size limit, context-menu message).
The extension itself was not loaded in a real Chrome while writing it; load it unpacked as described above to verify.

## Limitations

- Credentials are stored in `chrome.storage.local` (readable by the extension only, **not encrypted**): Basic auth needs the password
  on every request. Use HTTPS for any non-local backend and a dedicated account.
- No translation on pages where extensions cannot run (`chrome://`, the Chrome Web Store, the built-in PDF viewer) or inside iframes
  (the content script runs in the top frame only).
- Not packaged for the Chrome Web Store (no store listing, privacy policy or 128px promo assets).
