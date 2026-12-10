const $ = (id) => document.getElementById(id);
const DEFAULTS = {
  backendUrl: "http://localhost:8080", username: "", password: "",
  script: "arabic", sourceLanguage: "auto", autoTranslate: true,
};

function say(text, kind = "") {
  const node = $("message");
  node.textContent = text;
  node.className = kind;
}

function setStatus(text, kind = "") {
  const node = $("status");
  node.textContent = text;
  node.className = "status " + kind;
}

async function loadSettings() {
  const s = { ...DEFAULTS, ...(await chrome.storage.local.get(DEFAULTS)) };
  $("backendUrl").value = s.backendUrl;
  $("username").value = s.username;
  $("password").value = s.password;
  $("script").value = s.script;
  $("sourceLanguage").value = s.sourceLanguage;
  $("autoTranslate").checked = s.autoTranslate;
  return s;
}

// "http://host:8080/" -> "http://host:8080"; keeps an optional sub-path (reverse proxy).
function normaliseUrl(value) {
  const url = new URL(value.trim());
  if (url.protocol !== "http:" && url.protocol !== "https:") throw new Error("bad protocol");
  return url.origin + url.pathname.replace(/\/+$/, "");
}

async function ensureHostPermission(backendUrl) {
  const pattern = new URL(backendUrl).origin + "/*";
  if (await chrome.permissions.contains({ origins: [pattern] })) return true;
  return chrome.permissions.request({ origins: [pattern] });
}

async function refreshStatus() {
  const s = await loadSettings();
  if (!s.username || !s.password) return setStatus("Not signed in", "err");
  setStatus("Checking credentials…");
  const res = await chrome.runtime.sendMessage({ type: "me" });
  if (res.ok) {
    setStatus(`Signed in as ${res.data.username} (${res.data.roles.join(", ")})`, "ok");
    $("account").open = false;
  } else {
    setStatus(res.message, "err");
  }
}

async function saveCredentials() {
  let backendUrl;
  try { backendUrl = normaliseUrl($("backendUrl").value); }
  catch { say("Please enter a valid URL such as http://localhost:8080", "err"); return false; }
  const username = $("username").value.trim();
  const password = $("password").value;
  if (!username || !password) { say("Enter a username and a password.", "err"); return false; }
  if (!(await ensureHostPermission(backendUrl))) { say("Permission to reach that server was denied.", "err"); return false; }
  await chrome.storage.local.set({ backendUrl, username, password });
  $("backendUrl").value = backendUrl;
  return true;
}

async function signIn() {
  $("save").disabled = true;
  try {
    if (!(await saveCredentials())) return;
    const res = await chrome.runtime.sendMessage({ type: "me" });
    say(res.ok ? "Signed in ✓" : res.message, res.ok ? "ok" : "err");
    await refreshStatus();
  } finally { $("save").disabled = false; }
}

async function createAccount() {
  $("register").disabled = true;
  try {
    // Register against the server typed in the form (permission requested from this click).
    let backendUrl;
    try { backendUrl = normaliseUrl($("backendUrl").value); }
    catch { return say("Please enter a valid URL such as http://localhost:8080", "err"); }
    if (!(await ensureHostPermission(backendUrl))) return say("Permission to reach that server was denied.", "err");
    await chrome.storage.local.set({ backendUrl });
    const username = $("username").value.trim();
    const password = $("password").value;
    const res = await chrome.runtime.sendMessage({ type: "register", username, password });
    if (!res.ok) return say(res.message, "err");
    say(`Account “${res.data.username}” created.`, "ok");
    await signIn();
  } finally { $("register").disabled = false; }
}

// ---- Direct text entry ----------------------------------------------------------------------
const MAX_CHARS = 5000;   // backend limit (app.limits.max-text-length)
let draftTimer = null;

function updateCounter() {
  const length = $("input").value.length;
  $("counter").textContent = `${length} / ${MAX_CHARS}`;
  $("counter").classList.toggle("err", length > MAX_CHARS);
  $("translate").disabled = $("input").value.trim() === "" || length > MAX_CHARS;
}

function copyText(text) {
  if (navigator.clipboard && navigator.clipboard.writeText) return navigator.clipboard.writeText(text);
  return Promise.reject(new Error("clipboard unavailable"));
}

function showResult(data, errorMessage, text) {
  const box = $("result");
  box.replaceChildren();   // text nodes only: never insert a translation as HTML
  box.hidden = false;
  if (!data) {
    const p = document.createElement("p");
    p.className = "err";
    p.textContent = errorMessage;
    box.append(p);
    return;
  }
  const arabic = data.script === "arabic";
  const tr = document.createElement("div");
  tr.className = "tr";
  tr.dir = arabic ? "rtl" : "ltr";
  tr.lang = arabic ? "ar-MA" : "en";
  tr.textContent = data.translation;
  const meta = document.createElement("div");
  meta.className = "meta";
  meta.textContent = `${data.detectedSourceLanguage} → Darija · ${data.latencyMs} ms`;
  const copy = document.createElement("button");
  copy.textContent = "Copy";
  copy.addEventListener("click", () => copyText(data.translation).then(
    () => { copy.textContent = "Copied ✓"; }, () => { copy.textContent = "Copy failed"; }));
  const toggle = document.createElement("button");
  toggle.textContent = arabic ? "Latin letters" : "Arabic letters";
  toggle.addEventListener("click", () => translateTyped(arabic ? "latin" : "arabic"));
  const actions = document.createElement("div");
  actions.className = "actions";
  actions.append(copy, toggle);
  box.append(tr, meta, actions);
}

async function translateTyped(scriptOverride) {
  const text = $("input").value.trim();
  if (!text || text.length > MAX_CHARS) return;
  const button = $("translate");
  button.disabled = true;
  button.textContent = "Translating…";
  try {
    const res = await chrome.runtime.sendMessage({ type: "translate", text, script: scriptOverride });
    if (res.ok) showResult(res.data);
    else showResult(null, res.message);
  } catch {
    showResult(null, "The extension was reloaded. Close and reopen this popup.");
  } finally {
    button.textContent = "Translate";
    updateCounter();
  }
}

$("input").addEventListener("input", () => {
  updateCounter();
  clearTimeout(draftTimer);   // keep the draft if the popup closes before translating
  draftTimer = setTimeout(() => chrome.storage.local.set({ draft: $("input").value }), 300);
});
$("input").addEventListener("keydown", (event) => {
  if (event.key === "Enter" && (event.ctrlKey || event.metaKey)) {
    event.preventDefault();
    translateTyped();
  }
});
$("translate").addEventListener("click", () => translateTyped());
chrome.storage.local.get({ draft: "" }).then(({ draft }) => { $("input").value = draft; updateCounter(); });

// Preferences apply immediately, without the sign-in button.
for (const id of ["script", "sourceLanguage"]) {
  $(id).addEventListener("change", () => chrome.storage.local.set({ [id]: $(id).value }));
}
$("autoTranslate").addEventListener("change", () => chrome.storage.local.set({ autoTranslate: $("autoTranslate").checked }));
$("save").addEventListener("click", signIn);
$("register").addEventListener("click", createAccount);

refreshStatus();
