// Darija Translator: content script.
// Translates the text you select and shows the result in a small bubble (Shadow DOM, so the page's
// CSS cannot affect it). All network access goes through the background service worker.
(() => {
  "use strict";
  if (window.__darijaTranslatorLoaded) return;
  window.__darijaTranslatorLoaded = true;

  const MIN_CHARS = 2;
  const MAX_CHARS = 5000;      // same limit as the backend (app.limits.max-text-length)
  const DEBOUNCE_MS = 350;

  let autoTranslate = true;
  let host = null;
  let shadow = null;
  let anchor = null;
  let requestSeq = 0;
  let lastText = "";
  let timer = null;

  chrome.storage.local.get({ autoTranslate: true }).then((v) => { autoTranslate = v.autoTranslate !== false; });
  chrome.storage.onChanged.addListener((changes, area) => {
    if (area === "local" && changes.autoTranslate) autoTranslate = changes.autoTranslate.newValue !== false;
  });

  const CSS = `
    :host { all: initial; }
    .bubble { box-sizing: border-box; width: max-content; min-width: 200px; max-width: 340px; padding: 8px 12px 10px;
      font: 14px/1.45 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; color: #1b1f23; background: #fff;
      border: 1px solid #d0d7de; border-radius: 12px; box-shadow: 0 8px 28px rgba(0,0,0,.22); }
    @media (prefers-color-scheme: dark) {
      .bubble { color: #e6edf3; background: #1c2128; border-color: #3d444d; }
      button { border-color: #3d444d; }
    }
    .head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 2px; }
    .brand { font-size: 11px; font-weight: 600; letter-spacing: .04em; color: #0a7d4f; text-transform: uppercase; }
    .tr { margin: 6px 0; font-size: 19px; line-height: 1.6; white-space: pre-wrap; overflow-wrap: anywhere;
      font-family: "Noto Naskh Arabic", "Segoe UI", "Geeza Pro", Tahoma, system-ui, sans-serif; }
    .meta { font-size: 11px; opacity: .65; }
    .err { color: #cf222e; }
    .actions { display: flex; gap: 6px; margin-top: 8px; }
    button { font: inherit; font-size: 12px; color: inherit; cursor: pointer; background: transparent;
      border: 1px solid #d0d7de; border-radius: 8px; padding: 3px 10px; }
    button:hover { background: rgba(10,125,79,.12); }
    .x { border: 0; font-size: 18px; line-height: 1; padding: 0 4px; opacity: .6; }
    .spin { display: inline-block; width: 12px; height: 12px; margin-right: 8px; vertical-align: -2px;
      border: 2px solid #0a7d4f; border-right-color: transparent; border-radius: 50%; animation: s .7s linear infinite; }
    @keyframes s { to { transform: rotate(360deg); } }
  `;

  // Builds DOM with textContent only: translations are never inserted as HTML.
  function el(tag, props = {}, ...children) {
    const node = document.createElement(tag);
    for (const [key, value] of Object.entries(props)) {
      if (key === "class") node.className = value;
      else if (key.startsWith("on")) node.addEventListener(key.slice(2), value);
      else node.setAttribute(key, value);
    }
    for (const child of children) node.append(child);
    return node;
  }

  function readSelection() {
    const active = document.activeElement;
    if (active && (active.tagName === "TEXTAREA" ||
        (active.tagName === "INPUT" && /^(text|search|url|tel|email)$/i.test(active.type)))) {
      try {
        const text = active.value.substring(active.selectionStart, active.selectionEnd).trim();
        if (text) return { text, rect: active.getBoundingClientRect() };
      } catch { /* some input types do not expose a selection */ }
    }
    const selection = window.getSelection();
    if (!selection || selection.isCollapsed || selection.rangeCount === 0) return null;
    const text = selection.toString().trim();
    if (!text) return null;
    const range = selection.getRangeAt(0);
    const rect = typeof range.getBoundingClientRect === "function" ? range.getBoundingClientRect() : null;
    return { text, rect: rect || fallbackRect() };
  }

  function fallbackRect() {
    const left = Math.max(12, window.innerWidth / 2 - 170);
    return { left, right: left + 340, top: 60, bottom: 60 };
  }

  function mount() {
    if (host) return;
    host = document.createElement("div");
    host.id = "darija-translator-host";
    host.style.cssText = "all:initial;position:absolute;top:0;left:0;z-index:2147483647;";
    shadow = host.attachShadow({ mode: "open" });
    shadow.append(el("style", {}, CSS));
    document.documentElement.append(host);
  }

  function closeBubble() {
    requestSeq++;          // ignore any answer still on its way
    lastText = "";
    if (host) host.remove();
    host = shadow = null;
  }

  function render(content, rect) {
    mount();
    anchor = rect;
    const old = shadow.querySelector(".bubble");
    if (old) old.remove();
    const bubble = el("div", { class: "bubble", role: "dialog", "aria-label": "Darija translation" },
      el("div", { class: "head" },
        el("span", { class: "brand" }, "Darija"),
        el("button", { class: "x", "aria-label": "Close", onclick: closeBubble }, "×")),
      content);
    shadow.append(bubble);
    position(bubble, rect);
  }

  function position(bubble, rect) {
    const margin = 8;
    const width = bubble.offsetWidth;
    const height = bubble.offsetHeight;
    const viewportWidth = document.documentElement.clientWidth || window.innerWidth;
    const left = Math.min(Math.max(rect.left, margin), Math.max(margin, viewportWidth - width - margin));
    let top = rect.bottom + margin;
    if (top + height > window.innerHeight - margin && rect.top - height - margin > margin) {
      top = rect.top - height - margin;   // not enough room below: show above the selection
    }
    host.style.left = `${left + window.scrollX}px`;
    host.style.top = `${top + window.scrollY}px`;
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) return navigator.clipboard.writeText(text);
    const area = el("textarea", { style: "position:fixed;opacity:0" });
    area.value = text;
    document.body.append(area);
    area.select();
    const ok = document.execCommand("copy");
    area.remove();
    return ok ? Promise.resolve() : Promise.reject(new Error("copy failed"));
  }

  const loadingView = () => el("div", {}, el("span", { class: "spin" }), "Translating…");
  const errorView = (message) => el("div", { class: "err" }, message);

  function doneView(text, data) {
    const arabic = data.script === "arabic";
    const copy = el("button", {
      onclick: () => copyText(data.translation).then(
        () => { copy.textContent = "Copied ✓"; },
        () => { copy.textContent = "Copy failed"; }),
    }, "Copy");
    const toggle = el("button", {
      onclick: () => start(text, anchor, { force: true, script: arabic ? "latin" : "arabic" }),
    }, arabic ? "Latin" : "عربية");
    return el("div", {},
      el("div", { class: "tr", dir: arabic ? "rtl" : "ltr", lang: arabic ? "ar-MA" : "en" }, data.translation),
      el("div", { class: "meta" }, `${data.detectedSourceLanguage} → Darija · ${data.latencyMs} ms`),
      el("div", { class: "actions" }, copy, toggle));
  }

  async function start(text, rect, { force = false, script } = {}) {
    text = text.trim();
    if (!force && (text.length < MIN_CHARS || !/\p{L}/u.test(text))) return;
    const id = ++requestSeq;
    lastText = text;
    if (text.length > MAX_CHARS) {
      render(errorView(`The selection is too long (${text.length} / ${MAX_CHARS} characters).`), rect);
      return;
    }
    render(loadingView(), rect);
    let response;
    try {
      response = await chrome.runtime.sendMessage({ type: "translate", text, script });
    } catch {
      response = { ok: false, message: "The extension was reloaded. Please refresh this page." };
    }
    if (id !== requestSeq || !host) return;   // a newer selection or a close happened meanwhile
    render(response && response.ok ? doneView(text, response.data)
                                   : errorView((response && response.message) || "Unknown error"), rect);
  }

  function insideBubble(event) {
    return host !== null && event.composedPath().includes(host);
  }

  function scheduleAutoTranslate(event) {
    if (!autoTranslate || insideBubble(event)) return;
    clearTimeout(timer);
    timer = setTimeout(() => {
      const info = readSelection();
      if (!info || (host && info.text === lastText)) return;
      start(info.text, info.rect);
    }, DEBOUNCE_MS);
  }

  document.addEventListener("mouseup", scheduleAutoTranslate, true);
  document.addEventListener("keyup", (event) => {
    if (event.shiftKey || ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "a")) {
      scheduleAutoTranslate(event);
    }
  }, true);
  document.addEventListener("mousedown", (event) => { if (host && !insideBubble(event)) closeBubble(); }, true);
  document.addEventListener("keydown", (event) => { if (event.key === "Escape" && host) closeBubble(); }, true);

  // From the right-click menu (works even when automatic translation is off).
  chrome.runtime.onMessage.addListener((message) => {
    if (message && message.type === "show-selection-translation") {
      const info = readSelection();
      const text = (message.text || (info && info.text) || "").trim();
      if (text) start(text, info ? info.rect : fallbackRect(), { force: true });
    }
  });
})();
