/* Cortex native bridge: fetch-shim (/chat, /chats*), SpeechRecognition polyfill, long-press settings.
   Инжектируется в <head> до скриптов страницы. __CX_TOKEN подставляется нативной стороной. */
(function () {
  "use strict";
  var N = window.CortexNative;
  var TOK = window.__CX_TOKEN;
  if (!N || !TOK || window.__cx) return;

  var ORIGIN = location.origin;
  var seq = 0;
  var calls = {};
  var enc = new TextEncoder();
  var realFetch = window.fetch ? window.fetch.bind(window) : null;

  function abortError() {
    try { return new DOMException("Aborted", "AbortError"); }
    catch (_) { var e = new Error("Aborted"); e.name = "AbortError"; return e; }
  }

  function isApiUrl(u) {
    return u.indexOf(ORIGIN + "/chat") === 0;
  }

  window.fetch = function (input, init) {
    var url = typeof input === "string" ? input : (input && input.url) || "";
    if (!isApiUrl(url)) return realFetch ? realFetch(input, init) : Promise.reject(new TypeError("no fetch"));
    init = init || {};
    var method = String(init.method || "GET").toUpperCase();
    var body = typeof init.body === "string" ? init.body : "";
    var path = url.slice(ORIGIN.length);
    var signal = init.signal;

    return new Promise(function (resolve, reject) {
      if (signal && signal.aborted) { reject(abortError()); return; }
      var id = "r" + (++seq);
      var call = { resolve: resolve, reject: reject, ctrl: null, headSent: false, done: false, signal: signal, onAbort: null };
      calls[id] = call;
      if (signal) {
        call.onAbort = function () {
          if (call.done) return;
          call.done = true;
          try { N.cancel(TOK, id); } catch (_) {}
          if (call.headSent && call.ctrl) { try { call.ctrl.error(abortError()); } catch (_) {} }
          else reject(abortError());
          cleanup(id);
        };
        signal.addEventListener("abort", call.onAbort);
      }
      try { N.request(TOK, id, method, path, body); }
      catch (e) { cleanup(id); reject(new TypeError("native bridge: " + e)); }
    });
  };

  function cleanup(id) {
    var c = calls[id];
    if (!c) return;
    if (c.signal && c.onAbort) { try { c.signal.removeEventListener("abort", c.onAbort); } catch (_) {} }
    delete calls[id];
  }

  window.__cx = {
    head: function (id, status, ct) {
      var c = calls[id];
      if (!c || c.done) return;
      c.headSent = true;
      var init = { status: status, headers: { "Content-Type": ct } };
      var empty = status === 204 || status === 205 || status === 304;
      var stream = empty ? null : new ReadableStream({
        start: function (ctrl) { c.ctrl = ctrl; },
        cancel: function () { if (!c.done) { c.done = true; try { N.cancel(TOK, id); } catch (_) {} cleanup(id); } }
      });
      c.resolve(new Response(stream, init));
      if (empty) { c.done = true; cleanup(id); }
    },
    chunk: function (id, text) {
      var c = calls[id];
      if (!c || c.done || !c.ctrl) return;
      try { c.ctrl.enqueue(enc.encode(text)); } catch (_) {}
    },
    end: function (id) {
      var c = calls[id];
      if (!c || c.done) return;
      c.done = true;
      try { if (c.ctrl) c.ctrl.close(); } catch (_) {}
      cleanup(id);
    },
    fail: function (id, msg) {
      var c = calls[id];
      if (!c || c.done) return;
      c.done = true;
      if (c.headSent && c.ctrl) { try { c.ctrl.error(new TypeError(String(msg))); } catch (_) {} }
      else c.reject(new TypeError(String(msg)));
      cleanup(id);
    }
  };

  /* ── SpeechRecognition polyfill (нативный android.speech.SpeechRecognizer) ── */
  var activeRec = null;

  function NativeSpeechRecognition() {
    this.lang = "ru-RU";
    this.continuous = true;
    this.interimResults = true;
    this.maxAlternatives = 1;
    this.onresult = null; this.onerror = null; this.onend = null; this.onstart = null;
    this._finals = [];
    this._interim = "";
    this._running = false;
  }
  NativeSpeechRecognition.prototype._results = function () {
    var list = [];
    function item(t, fin) { var a = [{ transcript: t, confidence: 0.9 }]; a.isFinal = fin; return a; }
    for (var i = 0; i < this._finals.length; i++) list.push(item(this._finals[i], true));
    if (this._interim) list.push(item(this._interim, false));
    return list;
  };
  NativeSpeechRecognition.prototype._emit = function (name, ev) {
    var h = this["on" + name];
    if (typeof h === "function") { try { h.call(this, ev || {}); } catch (e) { console.error(e); } }
  };
  NativeSpeechRecognition.prototype.start = function () {
    if (this._running) throw new Error("already started");
    this._running = true;
    this._interim = "";
    activeRec = this;
    try { N.speechStart(TOK, String(this.lang || "ru-RU")); }
    catch (e) { this._running = false; throw e; }
  };
  NativeSpeechRecognition.prototype.stop = function () {
    try { N.speechStop(TOK); } catch (_) {}
  };
  NativeSpeechRecognition.prototype.abort = function () {
    try { N.speechAbort(TOK); } catch (_) {}
  };

  window.__cx.sr = function (type, text) {
    var r = activeRec;
    if (!r) return;
    if (type === "start") { r._emit("start"); return; }
    if (type === "partial") {
      r._interim = text;
      r._emit("result", { resultIndex: r._finals.length, results: r._results() });
      return;
    }
    if (type === "final") {
      r._interim = "";
      if (text) r._finals.push(text);
      r._emit("result", { resultIndex: Math.max(0, r._finals.length - 1), results: r._results() });
      return;
    }
    if (type === "error") { r._emit("error", { error: text }); return; }
    if (type === "end") {
      r._running = false;
      if (activeRec === r) activeRec = null;
      r._emit("end");
    }
  };

  window.SpeechRecognition = NativeSpeechRecognition;
  window.webkitSpeechRecognition = NativeSpeechRecognition;


  /* ── Сохранение файлов (blob: <a download>) через нативный MediaStore ── */
  var blobs = {};
  var origCreate = URL.createObjectURL.bind(URL);
  URL.createObjectURL = function (b) {
    var u = origCreate(b);
    blobs[u] = b;
    setTimeout(function () { delete blobs[u]; }, 15000);
    return u;
  };
  document.addEventListener("click", function (e) {
    var a = e.target && e.target.closest ? e.target.closest("a[download]") : null;
    if (!a) return;
    var b = blobs[a.getAttribute("href") || ""];
    if (!b) return;
    e.preventDefault();
    e.stopPropagation();
    var name = a.getAttribute("download") || "cortex.txt";
    var fr = new FileReader();
    fr.onload = function () {
      var s = String(fr.result || "");
      var i = s.indexOf(",");
      try { N.saveFile(TOK, name, b.type || "application/octet-stream", s.slice(i + 1)); } catch (_) {}
    };
    fr.readAsDataURL(b);
  }, true);

  /* ── Настройки: долгое нажатие на логотип или на статус ── */
  function bindLongPress(el) {
    if (!el || el.__cxLp) return;
    el.__cxLp = true;
    var t = null;
    function clear() { if (t) { clearTimeout(t); t = null; } }
    el.addEventListener("pointerdown", function () {
      clear();
      t = setTimeout(function () { t = null; try { N.openSettings(TOK); } catch (_) {} }, 650);
    });
    ["pointerup", "pointerleave", "pointercancel", "pointermove"].forEach(function (n) { el.addEventListener(n, clear); });
    el.addEventListener("contextmenu", function (e) { e.preventDefault(); });
  }
  function bindAll() {
    bindLongPress(document.querySelector(".brand"));
    bindLongPress(document.getElementById("status"));
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", bindAll);
  else bindAll();

  window.CortexNativeSettings = function () { try { N.openSettings(TOK); } catch (_) {} };
})();
