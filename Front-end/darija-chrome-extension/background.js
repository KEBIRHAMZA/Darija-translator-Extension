// Darija Translator: MV3 service worker.
// Only this worker talks to the backend, so credentials never reach web pages.

const DEFAULTS = {
  backendUrl: "http://localhost:8080",
  username: "",
  password: "",
  script: "arabic",          // "arabic" | "latin"
  sourceLanguage: "auto",
  autoTranslate: true,
};

const CACHE_LIMIT = 100;
const cache = new Map();

async function getSettings() {
  return { ...DEFAULTS, ...(await chrome.storage.local.get(DEFAULTS)) };
}

function basicAuthHeader(username, password) {
  // btoa() only accepts Latin-1: encode as UTF-8 bytes first.
  const bytes = new TextEncoder().encode(`${username}:${password}`);
  let binary = "";
  bytes.forEach((b) => { binary += String.fromCharCode(b); });
  return "Basic " + btoa(binary);
}

function friendlyMessage(status, body, retryAfter) {
  switch (status) {
    case 401: return "Wrong username or password. Click the extension icon to sign in.";
    case 413: return body?.message || "The selected text is too long.";
    case 429: return `Too many requests. Try again in ${retryAfter || "a few"} seconds.`;
    case 502: return "The translation service is unavailable, please try again.";
    default: return body?.message || `Unexpected error (HTTP ${status}).`;
  }
}

async function callApi(path, { method = "GET", body, auth = true } = {}) {
  const settings = await getSettings();
  const base = settings.backendUrl.replace(/\/+$/, "");
  const headers = { Accept: "application/json" };
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (auth) {
    if (!settings.username || !settings.password) {
      return { ok: false, status: 0, message: "Not signed in. Click the extension icon to log in." };
    }
    headers.Authorization = basicAuthHeader(settings.username, settings.password);
  }

  let response;
  try {
    response = await fetch(base + path, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    return { ok: false, status: 0, message: `Cannot reach the backend at ${base}. Is it running?` };
  }

  let data = null;
  try { data = await response.json(); } catch { /* empty or non JSON body */ }

  if (response.ok) return { ok: true, status: response.status, data };
  const retryAfter = response.headers.get("Retry-After");
  return { ok: false, status: response.status, message: friendlyMessage(response.status, data, retryAfter) };
}

async function translate(text, scriptOverride) {
  const settings = await getSettings();
  const script = scriptOverride || settings.script;
  const key = `${script}|${settings.sourceLanguage}|${text}`;
  if (cache.has(key)) return { ok: true, status: 200, data: cache.get(key) };

  const result = await callApi("/api/translate", {
    method: "POST",
    body: { text, sourceLanguage: settings.sourceLanguage, script },
  });
  if (result.ok) {
    if (cache.size >= CACHE_LIMIT) cache.delete(cache.keys().next().value);
    cache.set(key, result.data);
  }
  return result;
}

function handleMessage(message) {
  switch (message?.type) {
    case "translate": return translate(String(message.text ?? ""), message.script);
    case "me": return callApi("/api/me");
    case "register":
      return callApi("/api/auth/register", {
        method: "POST",
        auth: false,
        body: { username: message.username, password: message.password },
      });
    default: return Promise.resolve({ ok: false, status: 0, message: "Unknown message" });
  }
}

chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
  handleMessage(message).then(sendResponse, (e) => sendResponse({ ok: false, status: 0, message: String(e) }));
  return true; // keep the channel open for the async response
});

// Right-click menu: works even when automatic translation is switched off.
chrome.runtime.onInstalled.addListener(() => {
  chrome.contextMenus.create({
    id: "darija-translate",
    title: "Translate “%s” to Darija",
    contexts: ["selection"],
  });
});

chrome.contextMenus.onClicked.addListener((info, tab) => {
  if (info.menuItemId === "darija-translate" && tab?.id !== undefined) {
    chrome.tabs.sendMessage(tab.id, { type: "show-selection-translation", text: info.selectionText || "" })
      .catch(() => { /* page without content script (chrome:// pages, store...) */ });
  }
});
