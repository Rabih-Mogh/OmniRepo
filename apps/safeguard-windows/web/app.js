// The settings pages. They hold no rules of their own: they show what the service says
// and ask it for changes, and the service decides what waits.
(function () {
  "use strict";

  var STRINGS = window.STRINGS;
  var app = document.getElementById("app");
  var key = null;        // what the service answers to
  var state = null;      // what the service last said
  var fetchedAt = 0;     // when it said it, to count waits down from
  var lost = false;      // the service isn't answering
  var lang = "en";
  var note = null;       // a line about what the last thing asked for came to
  var shownKey = "";     // what the page on screen was drawn from
  var pointerDown = false;
  var drafts = {};       // what is being typed on a page, kept across redraws
  var addedNow = { site: [], keyword: [], app: [] };
  var route = "";
  var removal = null;    // the taking-off in hand: its ticket and when its hold ends
  var picker = null;     // the open apps to choose from, while they are being chosen
  var confirmLock = false;
  var keepNote = false;
  // The entry being taken off or kept for good. It is held here and never put in the
  // address, where the browser would keep it in its history and a blocked word would show.
  var target = null;

  // ---- Words ----

  function t(name) {
    var text = (STRINGS[lang] && STRINGS[lang][name]) || STRINGS.en[name] || name;
    for (var i = 1; i < arguments.length; i++) text = text.split("{" + (i - 1) + "}").join(String(arguments[i]));
    return text;
  }

  // Arabic counts in six ways, English in two.
  function plural(n, base) {
    if (lang === "ar") {
      var forms = STRINGS.ar[base + "_ar"];
      var h = n % 100;
      var i = n === 0 ? 0 : n === 1 ? 1 : n === 2 ? 2 : h >= 3 && h <= 10 ? 3 : h >= 11 ? 4 : 5;
      return forms[i].split("{0}").join(String(n));
    }
    return t(base + (n === 1 ? "_one" : "_other"), n);
  }

  function period(hours) {
    if (hours === 168) return t("week");
    return hours % 24 === 0 ? plural(hours / 24, "days") : plural(hours, "hours");
  }

  function left(ms, held) {
    if (held) return t("left_held");
    var now = Math.max(0, ms - (Date.now() - fetchedAt));
    if (now < 60000) return t("left_soon");
    var minutes = Math.ceil(now / 60000);
    var h = Math.floor(minutes / 60), m = minutes % 60;
    return h > 0 ? t("left_hm", h, m) : t("left_m", m);
  }

  function clock(minutes) {
    var h = Math.floor(minutes / 60), m = minutes % 60;
    return (h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m;
  }

  function minutesOf(text) {
    var m = /^(\d{1,2}):(\d{2})$/.exec(text || "");
    return m ? Math.min(1439, Number(m[1]) * 60 + Number(m[2])) : 0;
  }

  function daysText(mask) {
    if (mask === 127) return t("every_day");
    if (mask === 62) return t("weekdays");
    var names = STRINGS[lang].days_short, out = [];
    [1, 2, 3, 4, 5, 6, 0].forEach(function (d) { if (mask & (1 << d)) out.push(names[d]); });
    return out.join(t("comma"));
  }

  function hoursText(h) {
    return h.from === h.to ? t("work_all_day", daysText(h.days)) : t("work_span", daysText(h.days), clock(h.from), clock(h.to));
  }

  function describe(change) {
    var k = change.kind, v = change.value;
    if (k === "drop" || k === "forever") {
      var which = change.list === "keyword" ? "keyword" : change.list;
      if (v == null) return t("change_" + k + "_a" + (which === "app" ? "n" : "") + "_" + which);
      return t("change_" + k + "_" + which, v);
    }
    if (k === "limit") return t("change_put_limit", change.limit.name);
    if (k === "dropLimit") {
      var l = state.limits.filter(function (x) { return x.id === change.id; })[0];
      return t("change_drop_limit", l ? l.name : change.id);
    }
    if (k === "wait") return t("change_wait", period(change.hours));
    if (k === "safe") return t("change_safe_off");
    if (k === "feed") return change.swipes == null ? t("change_feed_off") : t("change_feed", change.swipes);
    if (k === "work") return change.hours == null ? t("change_work_off") : t("change_work", hoursText(change.hours));
    if (k === "unlock") return t("change_unlock");
    return k;
  }

  // ---- Building the page ----

  function h(tag, attrs) {
    var el = document.createElement(tag);
    if (attrs) Object.keys(attrs).forEach(function (name) {
      var value = attrs[name];
      if (value == null || value === false) return;
      if (name === "class") el.className = value;
      else if (name === "text") el.textContent = value;
      else if (name.slice(0, 2) === "on") el.addEventListener(name.slice(2), value);
      else if (name === "checked" || name === "disabled" || name === "value") el[name] = value;
      else el.setAttribute(name, value === true ? "" : value);
    });
    for (var i = 2; i < arguments.length; i++) add(el, arguments[i]);
    return el;
  }

  function add(el, child) {
    if (child == null || child === false) return;
    if (Array.isArray(child)) child.forEach(function (c) { add(el, c); });
    else el.appendChild(typeof child === "string" ? document.createTextNode(child) : child);
  }

  var ICONS = {
    shield: ["M12 3l7 3v5c0 4.6-3 8.3-7 10-4-1.7-7-5.4-7-10V6l7-3z", "M8.8 12.2l2.3 2.3 4.2-4.4"],
    shieldoff: ["M12 3l7 3v5c0 4.6-3 8.3-7 10-4-1.7-7-5.4-7-10V6l7-3z", "M9.5 9.5l5 5M14.5 9.5l-5 5"],
    lock: ["M6.5 11h11v9h-11z", "M8.5 11V8a3.5 3.5 0 017 0v3"],
    hourglass: ["M7 4h10M7 20h10", "M8 4c0 4 4 5 4 8s-4 4-4 8M16 4c0 4-4 5-4 8s4 4 4 8"],
    apps: ["M5 5h6v6H5zM13 5h6v6h-6zM5 13h6v6H5zM13 13h6v6h-6z"],
    globe: ["M12 3a9 9 0 100 18 9 9 0 000-18z", "M3 12h18M12 3c3 3.2 3 14.8 0 18M12 3c-3 3.2-3 14.8 0 18"],
    words: ["M5 7h14M5 12h14M5 17h9"],
    search: ["M11 5a6 6 0 100 12 6 6 0 000-12z", "M15.5 15.5L20 20"],
    video: ["M9 3.5h6a2 2 0 012 2v13a2 2 0 01-2 2H9a2 2 0 01-2-2v-13a2 2 0 012-2z", "M10.5 9.3l4 2.7-4 2.7z"],
    work: ["M4 8h16v11H4z", "M9 8V5h6v3"],
    chevron: ["M9 6l6 6-6 6"],
    back: ["M15 6l-6 6 6 6"],
  };

  function icon(name, cls) {
    var ns = "http://www.w3.org/2000/svg";
    var svg = document.createElementNS(ns, "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("fill", "none");
    svg.setAttribute("stroke", "currentColor");
    svg.setAttribute("stroke-width", "1.8");
    svg.setAttribute("stroke-linecap", "round");
    svg.setAttribute("stroke-linejoin", "round");
    svg.setAttribute("aria-hidden", "true");
    if (cls) svg.setAttribute("class", cls);
    ICONS[name].forEach(function (d) {
      var path = document.createElementNS(ns, "path");
      path.setAttribute("d", d);
      svg.appendChild(path);
    });
    return svg;
  }

  function top(title, backTo) {
    return h("div", { class: "top" },
      h("a", { class: "back", href: backTo || "#/", "aria-label": t("back"), title: t("back") }, icon("back")),
      h("h1", { text: title }));
  }

  function noteLine() {
    if (!note) return null;
    return h("p", { class: "note" + (note.wait ? " wait" : ""), role: "status", text: note.text });
  }

  function toggle(id, checked, onchange, label) {
    return h("span", { class: "switch" },
      h("input", { type: "checkbox", id: id, checked: checked, onchange: onchange, "aria-label": label }), h("i"));
  }

  function stops(name, values, current, label, onpick, multi) {
    return h("div", { class: "stops", role: multi ? "group" : "radiogroup" }, values.map(function (v) {
      return h("label", { class: "stop" },
        h("input", {
          type: multi ? "checkbox" : "radio", name: name, id: name + "-" + v,
          checked: multi ? (current & (1 << v)) !== 0 : current === v,
          onchange: function (e) { onpick(v, e.target.checked); },
        }),
        h("span", { text: label(v) }));
    }));
  }

  // ---- Talking to the service ----

  function api(method, path, body) {
    return fetch("/api/" + path, {
      method: method,
      headers: { "X-Safeguard-Key": key || "", "Content-Type": "application/json" },
      body: body ? JSON.stringify(body) : undefined,
      cache: "no-store",
    }).then(function (r) {
      if (r.status === 401) { key = null; throw new Error("key"); }
      if (!r.ok) throw new Error("status " + r.status);
      return r.json();
    });
  }

  function refresh(force) {
    if (!key) { draw(true); return Promise.resolve(); }
    return api("GET", "state").then(function (s) {
      state = s;
      fetchedAt = Date.now();
      lost = false;
      lang = s.lang || s.culture || "en";
      draw(force);
    }).catch(function () {
      lost = key != null;
      draw(true);
    });
  }

  // What became of something asked for, in a line, and the page drawn again.
  function settle(outcome, quiet) {
    var r = outcome.result;
    if (r === "queued") note = { text: t("queued", left(outcome.left + (Date.now() - fetchedAt))), wait: true };
    else if (r === "held") note = { text: t("work_held", outcome.until || ""), wait: true };
    else if (r === "invalid") note = { text: t("invalid") };
    else if (r === "nothing") note = quiet ? null : { text: t("nothing_changed") };
    else note = null;
    return refresh(true).then(function () { return outcome; });
  }

  function ask(change, quiet) {
    return api("POST", "ask", { change: change }).then(function (o) { return settle(o, quiet); });
  }

  function withdraw(token) {
    return api("POST", "cancel", { token: token }).then(function () { note = null; return refresh(true); });
  }

  // To another page, keeping the line about what was just done so it is read there.
  function go(hash) {
    keepNote = true;
    if (location.hash === hash) { route = ""; draw(true); } else location.hash = hash;
  }

  // ---- The first page ----

  function home() {
    var s = state;
    var out = [];
    out.push(h("div", { class: "top" },
      h("div", { class: "brand" }, icon("shield"), h("span", { text: t("app") }))));

    var band;
    if (!s.watching) band = h("section", { class: "band offline" }, icon("shieldoff", "sign"),
      h("div", { class: "grow" }, h("h2", { text: t("state_off_title") }), h("p", { text: t("state_off_body") })));
    else {
      band = h("section", { class: "band" + (s.locked ? " locked" : "") }, icon(s.locked ? "lock" : "shield", "sign"),
        h("div", { class: "grow" },
          h("h2", { text: t(s.locked ? "state_locked_title" : "state_open_title") }),
          h("p", { text: s.locked ? (s.bound ? t("state_bound_body") : t("state_locked_body", period(s.waitHours))) : t("state_open_body") })));
    }
    if (s.pending.length > 0) {
      var soonest = s.pending.slice().sort(function (a, b) { return a.left - b.left; })[0];
      band.querySelector(".grow").appendChild(h("a", { class: "chip", href: "#/waiting" }, icon("hourglass"),
        h("span", { class: "num", text: plural(s.pending.length, "waiting_count") + " · " + t("waiting_next", left(soonest.left, soonest.held)) })));
    }
    out.push(band);
    out.push(noteLine());
    if (s.working) out.push(h("p", { class: "note", text: t("work_now", s.workingUntil || "") }));

    out.push(h("div", { class: "label", text: t("today_title") }));
    var rows = s.limits.map(function (l) {
      var sub, bar = null;
      if (l.state === "hours") sub = l.until ? t("limit_closed_until", l.until) : t("limit_closed_always");
      else if (l.minutes == null) sub = t("limit_no_allowance");
      else {
        var used = Math.min(l.minutes, Math.floor(l.usedSeconds / 60));
        sub = t("limit_spent", used, l.minutes);
        bar = h("div", { class: "bar" + (l.state === "spent" ? " full" : "") }, h("i"));
        bar.firstChild.style.width = (l.minutes === 0 ? 100 : Math.min(100, (l.usedSeconds / 60 / l.minutes) * 100)) + "%";
      }
      return h("a", { class: "row", href: "#/limit/" + encodeURIComponent(l.id) },
        h("div", { class: "grow" },
          h("div", { class: "name", text: l.name }),
          h("div", { class: "sub num", text: sub }),
          bar,
          l.waiting ? h("div", { class: "sub wait", text: t("limit_waiting") }) : null),
        icon("chevron", "chev"));
    });
    rows.push(h("a", { class: "row", href: "#/limit/new" }, h("div", { class: "grow" }, h("div", { class: "name", text: t("limits_change") })), icon("chevron", "chev")));
    out.push(h("section", { class: "panel flush" }, rows));

    out.push(h("div", { class: "label", text: t("blocked_title") }));
    out.push(h("div", { class: "tiles" },
      tile("app", "apps", "tile_apps"), tile("site", "globe", "tile_sites"), tile("keyword", "words", "tile_words")));

    out.push(h("div", { class: "label", text: t("more_title") }));
    var safeSub = s.safe.on ? (s.safe.leaving != null ? t("safe_leaving", left(s.safe.leaving)) : t("on")) : t("off");
    out.push(h("section", { class: "panel flush" },
      link("#/safe", "search", t("safe_title"), safeSub),
      link("#/feed", "video", t("feed_title"), s.feed.limit == null ? t("feed_off") : t("feed_used", s.feed.used, s.feed.limit)),
      link("#/work", "work", t("work_title"), s.work ? hoursText(s.work) : t("work_none")),
      link("#/locking", "lock", t("lock_page"), (s.locked ? t("lock_on_title") : t("lock_off_title")) + " · " + period(s.waitHours)),
      s.pending.length > 0 ? link("#/waiting", "hourglass", t("waiting_title"), plural(s.pending.length, "waiting_count")) : null));

    out.push(h("footer", null,
      h("span", { class: "num", text: t("version", s.version) }),
      h("button", { class: "btn", text: t("language"), onclick: function () {
        api("POST", "lang", { lang: lang === "ar" ? "en" : "ar" }).then(function () { return refresh(true); });
      } })));
    return out;
  }

  function tile(list, glyph, label) {
    return h("a", { class: "tile", href: "#/list/" + list }, icon(glyph),
      h("b", { class: "num", text: String(state.lists[list].count) }), h("span", { text: t(label) }));
  }

  function link(href, glyph, name, sub) {
    return h("a", { class: "row", href: href }, icon(glyph, "icon"),
      h("div", { class: "grow" }, h("div", { class: "name", text: name }), h("div", { class: "sub num", text: sub })),
      icon("chevron", "chev"));
  }

  // ---- The three blocked lists ----

  var LISTS = {
    app: { title: "apps_title", about: "apps_about", detail: "apps_detail", hint: "apps_hint" },
    site: { title: "sites_title", about: "sites_about", hint: "sites_hint" },
    keyword: { title: "keywords_title", about: "keywords_about", hint: "keywords_hint" },
  };

  function listPage(list) {
    var meta = LISTS[list], s = state.lists[list], out = [];
    var draft = drafts["add-" + list] || (drafts["add-" + list] = { text: "", error: null });
    out.push(top(t(meta.title)));
    out.push(h("p", { class: "about", text: t(meta.about) + (meta.detail ? " " + t(meta.detail) : "") }));

    function addEntry(value) {
      value = (value || "").trim();
      if (!value) return;
      if (list === "site" && !/^(https?:\/\/)?([^\s\/.@]+\.)+[^\s\/.@]+(\/\S*)?$/i.test(value)) {
        draft.error = t("sites_error");
        draw(true);
        return;
      }
      draft.error = null;
      api("POST", "ask", { change: { kind: "add", list: list, value: value } }).then(function (o) {
        if (o.result === "invalid") draft.error = list === "site" ? t("sites_error") : t("invalid");
        else {
          draft.text = "";
          if (o.result === "done") addedNow[list].push({ value: value, at: Date.now() });
        }
        picker = null;
        return settle(o, true);
      });
    }

    out.push(h("form", { class: "field", onsubmit: function (e) { e.preventDefault(); addEntry(draft.text); } },
      h("input", {
        type: "text", id: "add-" + list, value: draft.text, placeholder: t(meta.hint), autocomplete: "off", spellcheck: "false",
        dir: list === "site" ? "ltr" : "auto", "aria-label": t(meta.hint),
        oninput: function (e) { draft.text = e.target.value; },
      }),
      h("button", { class: "btn fill", type: "submit", text: t("add") })));
    if (draft.error) out.push(h("p", { class: "error", text: draft.error }));
    if (list === "app") out.push(openApps(function (p) { addEntry(p.label || p.app); }));
    out.push(noteLine());

    if (s.items == null) {
      // Out of sight. What was added on this visit can still be taken back.
      var recent = addedNow[list].filter(function (a) { return Date.now() - a.at < 5 * 60000; });
      if (recent.length > 0) out.push(h("section", { class: "panel flush" }, recent.map(function (a) {
        return h("div", { class: "row static" },
          h("div", { class: "grow" }, h("div", { class: "name", dir: "auto", text: a.value }), h("div", { class: "sub", text: t("added_now") })),
          h("button", { class: "btn small", text: t("undo"), onclick: function () { undo(list, a.value); } }));
      })));
      if (s.count > 0) out.push(h("section", { class: "panel" },
        h("h2", { class: "num", text: t("hidden_title") + " · " + s.count }),
        h("p", { text: t("hidden_body") }),
        state.showAsked ? h("p", { class: "note wait", text: t("show_locking") }) : null,
        h("div", { class: "btns" }, h("button", { class: "btn", text: t("show"), onclick: function () {
          api("POST", "show").then(function (o) {
            note = o.result === "unwatched" ? { text: t("show_unwatched") } : null;
            return refresh(true);
          });
        } }))));
      else out.push(h("section", { class: "panel" }, h("p", { class: "about", text: t("none_yet") })));
      return out;
    }

    out.push(h("p", { class: "note", text: t("removal_note", period(state.waitHours)) }));
    if (s.items.length === 0) out.push(h("section", { class: "panel" }, h("p", { class: "about", text: t("none_yet") })));
    else out.push(h("section", { class: "panel flush" }, s.items.map(function (item) {
      var sub = null, actions = [];
      if (item.state === "forever") sub = h("div", { class: "sub", text: t("forever_done") });
      else if (item.state === "warming") {
        sub = h("div", { class: "sub wait num", text: t("forever_in", left(item.left)) });
        actions.push(h("button", { class: "btn small", text: t("withdraw"), onclick: function () { withdraw(item.token); } }));
      } else if (item.state === "leaving") {
        sub = h("div", { class: "sub wait num", text: t("leaving_in", left(item.left, item.left <= 0)) });
        actions.push(h("button", { class: "btn small fill", text: t("keep"), onclick: function () { withdraw(item.token); } }));
      } else if (item.state === "fresh") {
        sub = h("div", { class: "sub", text: t("added_now") });
        actions.push(h("button", { class: "btn small", text: t("undo"), onclick: function () { undo(list, item.value); } }));
      } else {
        actions.push(h("button", { class: "btn small quiet", title: t("forever_item"), "aria-label": t("forever_item") + ": " + item.value,
          onclick: function () { target = { list: list, value: item.value }; go("#/forever"); } }, icon("lock")));
        actions.push(h("button", { class: "btn small", text: t("take_off"),
          onclick: function () { target = { list: list, value: item.value }; go("#/remove"); } }));
      }
      return h("div", { class: "row static" },
        h("div", { class: "grow" }, h("div", { class: "name", dir: "auto", text: item.value }), sub), actions);
    })));
    out.push(h("div", { class: "btns" },
      h("button", { class: "btn quiet", text: t("hide"), onclick: function () { api("POST", "hide").then(function () { return refresh(true); }); } }),
      h("span", { class: "note num", text: t("shown_for", left(state.shownLeft)) })));
    return out;
  }

  function undo(list, value) {
    api("POST", "removal/begin", { list: list, value: value }).then(function (o) {
      addedNow[list] = addedNow[list].filter(function (a) { return a.value !== value; });
      if (o.result === "ticket" || o.result === "hidden") { note = null; return refresh(true); }
      return settle(o, true);
    });
  }

  // The apps that are open, to choose one from.
  function openApps(onpick) {
    var out = [h("div", { class: "btns" }, h("button", { class: "btn small", type: "button", text: t("apps_choose"), onclick: function () {
      picker = { programs: null };
      draw(true);
      // The first asking tells the watcher to send them; the second brings them.
      api("GET", "programs").then(function () {
        setTimeout(function () {
          api("GET", "programs").then(function (r) { if (picker) { picker.programs = r.programs; draw(true); } });
        }, 2500);
      });
    } }))];
    if (picker) {
      if (picker.programs == null) out.push(h("p", { class: "note", text: "…" }));
      else if (picker.programs.length === 0) out.push(h("p", { class: "note", text: t("apps_none_open") }));
      else out.push(h("section", { class: "panel flush" }, picker.programs.map(function (p) {
        return h("button", { class: "row", type: "button", onclick: function () { onpick(p); } },
          h("div", { class: "grow" }, h("div", { class: "name", text: p.label || p.app }), h("div", { class: "sub", dir: "ltr", text: p.app })));
      })));
    }
    return out;
  }

  // ---- Taking an entry off, slowly ----

  function removalPage(list, value) {
    var out = [top(t("removal_page"), "#/list/" + list)];
    var phrase = lang === "ar" ? state.phraseAr : state.phraseEn;
    var draft = drafts.removal || (drafts.removal = { typed: "", error: null });
    if (!removal || removal.list !== list || removal.value !== value) {
      removal = { list: list, value: value, ticket: null, ends: 0, failed: null };
      api("POST", "removal/begin", { list: list, value: value }).then(function (o) {
        if (!removal || removal.value !== value) return;
        if (o.result === "ticket") { removal.ticket = o.ticket; removal.ends = Date.now() + o.seconds * 1000; draw(true); }
        else if (o.result === "held") { removal.failed = t("work_held", o.until || ""); draw(true); }
        else { removal = null; settle(o, true).then(function () { go("#/list/" + list); }); }
      });
    }
    var keep = h("a", { class: "btn fill big", href: "#/list/" + list }, icon("shield"), h("span", { text: t("removal_keep") }));
    if (removal.failed) {
      out.push(h("section", { class: "slow" }, h("h2", { dir: "auto", text: t("removal_title", value) }), h("p", { text: removal.failed }), h("div", { class: "btns" }, keep)));
      return out;
    }

    var seconds = Math.max(0, Math.ceil((removal.ends - Date.now()) / 1000));
    var ready = removal.ticket != null && seconds === 0 && same(draft.typed, phrase);
    var ring = ringOf(removal.ticket ? seconds / state.pause : 1);
    var confirm = h("button", {
      class: "btn danger big num", id: "removal-confirm", disabled: !ready,
      text: t("removal_confirm"),
      onclick: function () {
        api("POST", "removal/confirm", { ticket: removal.ticket, typed: draft.typed }).then(function (o) {
          if (o.result === "wrong") { draft.error = t("removal_wrong"); draw(true); return; }
          if (o.result === "early") { removal.ends = Date.now() + o.seconds * 1000; draw(true); return; }
          if (o.result === "expired") { removal = null; drafts.removal = null; note = { text: t("removal_expired") }; go("#/list/" + list); return; }
          removal = null;
          drafts.removal = null;
          settle(o).then(function () { go("#/list/" + list); });
        });
      },
    });
    out.push(h("section", { class: "slow" },
      h("h2", { dir: "auto", text: t("removal_title", value) }),
      h("p", { text: t("removal_body", period(state.waitHours)) }),
      h("p", { text: t("removal_type") }),
      phraseLine(phrase, draft.typed),
      h("input", {
        type: "text", id: "removal-typed", value: draft.typed, autocomplete: "off", spellcheck: "false", "aria-label": t("removal_type"),
        oninput: function (e) { draft.typed = e.target.value; draft.error = null; draw(true); },
        onpaste: function (e) { e.preventDefault(); },
      }),
      draft.error ? h("p", { class: "error", text: draft.error }) : null,
      h("div", { class: "hold" }, ring, h("span", { class: "num", id: "removal-left", text: seconds > 0 || !removal.ticket ? t("removal_pause", seconds || state.pause) : t("removal_ready") })),
      h("div", { class: "btns" }, keep, confirm)));
    return out;
  }

  // The words alone, as the service compares them: no capitals, punctuation or optional Arabic signs.
  function plain(text) {
    return text.toLowerCase().replace(/[\u064B-\u0652\u0640]/g, "").replace(/[أإآ]/g, "ا")
      .replace(/[^\p{L}\p{N}]+/gu, " ").trim();
  }
  function same(a, b) { return plain(a) === plain(b); }

  // The sentence, with as much of it underlined as has been typed rightly so far.
  function phraseLine(phrase, typed) {
    var so = plain(typed), got = 0;
    if (so && plain(phrase).indexOf(so) === 0) {
      for (var k = 1; k <= phrase.length; k++) if (plain(phrase.slice(0, k)).length >= so.length) { got = k; break; }
    }
    return h("p", { class: "phrase" }, h("span", { class: "got", text: phrase.slice(0, got) }), phrase.slice(got));
  }

  function ringOf(share) {
    var ns = "http://www.w3.org/2000/svg", around = 2 * Math.PI * 21;
    var svg = document.createElementNS(ns, "svg");
    svg.setAttribute("class", "ring");
    svg.setAttribute("viewBox", "0 0 54 54");
    svg.setAttribute("aria-hidden", "true");
    ["track", "left"].forEach(function (cls) {
      var c = document.createElementNS(ns, "circle");
      c.setAttribute("class", cls);
      c.setAttribute("cx", "27"); c.setAttribute("cy", "27"); c.setAttribute("r", "21");
      if (cls === "left") {
        c.setAttribute("id", "removal-ring");
        c.style.strokeDasharray = String(around);
        c.style.strokeDashoffset = String(around * (1 - share));
      }
      svg.appendChild(c);
    });
    return svg;
  }

  // ---- Blocking for good ----

  function foreverPage(list, value) {
    var draft = drafts.forever || (drafts.forever = { typed: "", error: null });
    var warm = plural(state.warmUpHours, "hours");
    return [top(t("forever_page"), "#/list/" + list),
      h("section", { class: "slow" },
        h("h2", { dir: "auto", text: t("forever_title", value) }),
        h("ul", null,
          h("li", { text: t("forever_warm", warm) }), h("li", { text: t("forever_after") }),
          h("li", { text: t("forever_lock") }), h("li", { text: t("forever_limits") })),
        h("p", { text: t("forever_type") }),
        h("p", { class: "phrase", dir: "auto", text: value }),
        h("input", {
          type: "text", id: "forever-typed", value: draft.typed, autocomplete: "off", spellcheck: "false", dir: "auto", "aria-label": t("forever_type"),
          oninput: function (e) { draft.typed = e.target.value; draft.error = null; },
        }),
        draft.error ? h("p", { class: "error", text: draft.error }) : null,
        h("div", { class: "btns" },
          h("a", { class: "btn big", href: "#/list/" + list, text: t("cancel") }),
          h("button", { class: "btn danger big", text: t("forever_confirm", warm), onclick: function () {
            api("POST", "forever", { list: list, value: value, typed: draft.typed }).then(function (o) {
              if (o.result === "wrong") { draft.error = t("forever_wrong"); draw(true); return; }
              drafts.forever = null;
              settle(o).then(function () { go("#/list/" + list); });
            });
          } })))];
  }

  // ---- Waiting ----

  function waitingPage() {
    var out = [top(t("waiting_title")), h("p", { class: "about", text: t("waiting_about") })];
    if (state.pending.length === 0) out.push(h("section", { class: "panel" }, h("p", { class: "about", text: t("waiting_none") })));
    else out.push(h("section", { class: "panel flush wait" }, state.pending.map(function (p) {
      var keeps = p.change.kind === "drop";
      return h("div", { class: "row static" }, icon("hourglass", "icon"),
        h("div", { class: "grow" },
          h("div", { class: "name", dir: "auto", text: describe(p.change) }),
          h("div", { class: "sub num", text: t("waiting_in", left(p.left, p.held)) })),
        h("button", { class: "btn small", text: t(keeps ? "keep" : "withdraw"), onclick: function () { withdraw(p.token); } }));
    })));
    return out;
  }

  // ---- Locking and the waiting period ----

  function lockingPage() {
    var s = state, out = [top(t("lock_page")), noteLine()];
    var unlock = s.pending.filter(function (p) { return p.change.kind === "unlock"; })[0];
    if (!s.locked) {
      out.push(h("section", { class: "panel" }, h("h2", { text: t("lock_off_title") }), h("p", { text: t("lock_off_body") }),
        confirmLock ? null : h("div", { class: "btns" }, h("button", { class: "btn fill", onclick: function () { confirmLock = true; draw(true); } }, icon("lock"), h("span", { text: t("lock") })))));
      if (confirmLock) out.push(h("section", { class: "panel" }, h("h2", { text: t("lock_confirm_title") }),
        h("p", { text: t("lock_confirm_body", period(s.waitHours)) }),
        h("div", { class: "btns" },
          h("button", { class: "btn fill", text: t("lock"), onclick: function () { confirmLock = false; ask({ kind: "lock" }); } }),
          h("button", { class: "btn", text: t("cancel"), onclick: function () { confirmLock = false; draw(true); } }))));
    } else {
      out.push(h("section", { class: "panel" }, h("h2", { text: t("lock_on_title") }),
        h("p", { text: t(s.bound ? "lock_bound_body" : "lock_on_body", period(s.waitHours)) }),
        s.bound ? null : unlock
          ? h("div", { class: "btns" },
              h("span", { class: "note wait num", text: t("unlock_in", left(unlock.left, unlock.held)) }),
              h("button", { class: "btn small", text: t("withdraw"), onclick: function () { withdraw(unlock.token); } }))
          : h("div", { class: "btns" }, h("button", { class: "btn", text: t("unlock_ask"), onclick: function () { ask({ kind: "unlock" }); } }))));
    }

    out.push(h("div", { class: "label", text: t("wait_title") }));
    var shorter = s.pending.filter(function (p) { return p.change.kind === "wait"; })[0];
    out.push(h("section", { class: "panel" },
      h("p", { class: "about", text: t("wait_about") }),
      stops("wait", [1, 3, 6, 12, 24, 48, 72, 168], s.waitHours, function (v) { return period(v); }, function (v) { ask({ kind: "wait", hours: v }); }),
      shorter ? h("div", { class: "btns" },
        h("span", { class: "note wait num", text: t("wait_shorter", period(shorter.change.hours), left(shorter.left, shorter.held)) }),
        h("button", { class: "btn small", text: t("withdraw"), onclick: function () { withdraw(shorter.token); } })) : null));
    return out;
  }

  // ---- A limit ----

  function limitPage(id) {
    var existing = state.limits.filter(function (l) { return l.id === id; })[0];
    var isNew = id === "new" || !existing;
    var d = drafts["limit-" + id];
    if (!d) {
      d = drafts["limit-" + id] = existing
        ? { name: existing.name, apps: existing.apps.slice(), sites: existing.sites.join(", "), allowance: existing.minutes != null,
            minutes: existing.minutes == null ? 30 : existing.minutes, closed: existing.hours != null,
            from: existing.hours ? existing.hours.from : 540, to: existing.hours ? existing.hours.to : 1020, days: existing.hours ? existing.hours.days : 62,
            app: "", error: null }
        : { name: "", apps: [], sites: "", allowance: true, minutes: 30, closed: false, from: 540, to: 1020, days: 62, app: "", error: null };
    }

    function addApp(name) {
      name = (name || "").trim().toLowerCase().replace(/\.exe$/, "");
      if (name && d.apps.indexOf(name) < 0) d.apps.push(name);
      d.app = "";
      picker = null;
      draw(true);
    }

    function save() {
      var sites = d.sites.split(/[\s,،]+/).filter(Boolean);
      var bad = sites.filter(function (x) { return !/^(https?:\/\/)?([^\s\/.@]+\.)+[^\s\/.@]+(\/\S*)?$/i.test(x); });
      if (!d.name.trim()) { d.error = t("invalid"); draw(true); return; }
      if (bad.length > 0) { d.error = t("sites_error") + " " + bad.join(t("comma")); draw(true); return; }
      d.error = null;
      var limit = {
        id: isNew ? "l" + Date.now().toString(36) : id, name: d.name.trim(), apps: d.apps, sites: sites,
        minutes: d.allowance ? Math.max(0, Math.min(1440, Math.round(Number(d.minutes) || 0))) : null,
        hours: d.closed ? { from: d.from, to: d.to, days: d.days } : null,
      };
      ask({ kind: "limit", limit: limit }, true).then(function (o) {
        if (o.result === "done" || o.result === "nothing") { drafts["limit-" + id] = null; note = { text: t("limit_saved") }; go("#/"); }
      });
    }

    var out = [top(isNew ? t("limit_new") : existing.name)];
    out.push(h("section", { class: "panel form" },
      h("label", { class: "title", for: "limit-name", text: t("limit_name") }),
      h("div", { class: "field" }, h("input", { type: "text", id: "limit-name", value: d.name, autocomplete: "off", dir: "auto", oninput: function (e) { d.name = e.target.value; } })),

      h("label", { class: "title", for: "limit-sites", text: t("limit_sites") }),
      h("p", { class: "hint", text: t("limit_sites_about") }),
      h("div", { class: "field" }, h("input", { type: "text", id: "limit-sites", value: d.sites, autocomplete: "off", spellcheck: "false", dir: "ltr", placeholder: "example.com", oninput: function (e) { d.sites = e.target.value; } })),

      h("label", { class: "title", for: "limit-app", text: t("limit_apps") }),
      d.apps.length === 0 ? h("p", { class: "hint", text: t("limit_apps_none") }) : h("div", { class: "tags" }, d.apps.map(function (a) {
        return h("span", { class: "tag", dir: "ltr" }, a, h("button", { type: "button", "aria-label": t("take_off") + " " + a, text: "×", onclick: function () {
          d.apps = d.apps.filter(function (x) { return x !== a; });
          draw(true);
        } }));
      })),
      h("form", { class: "field", onsubmit: function (e) { e.preventDefault(); addApp(d.app); } },
        h("input", { type: "text", id: "limit-app", value: d.app, autocomplete: "off", spellcheck: "false", dir: "ltr", placeholder: t("limit_apps_hint"), oninput: function (e) { d.app = e.target.value; } }),
        h("button", { class: "btn", type: "submit", text: t("add") })),
      openApps(function (p) { addApp(p.app); }),

      h("div", { class: "inline" },
        h("label", { class: "title", for: "limit-allowance", text: t("limit_allowance") }),
        toggle("limit-allowance", d.allowance, function (e) { d.allowance = e.target.checked; draw(true); }, t("limit_allowance"))),
      d.allowance ? h("div", { class: "inline" },
        h("input", { type: "number", id: "limit-minutes", min: "0", max: "1440", value: String(d.minutes), "aria-label": t("limit_minutes"), oninput: function (e) { d.minutes = e.target.value; } }),
        h("span", { class: "hint", text: t("limit_minutes") })) : null,

      h("div", { class: "inline" },
        h("label", { class: "title", for: "limit-closed", text: t("limit_closed") }),
        toggle("limit-closed", d.closed, function (e) { d.closed = e.target.checked; draw(true); }, t("limit_closed"))),
      d.closed ? hoursFields("limit", d) : null));

    if (d.error) out.push(h("p", { class: "error", text: d.error }));
    out.push(noteLine());
    out.push(h("p", { class: "note", text: t("limit_locked_note", period(state.waitHours)) }));
    out.push(h("div", { class: "btns" },
      h("button", { class: "btn fill", text: t("save"), onclick: save }),
      isNew ? null : h("button", { class: "btn quiet", text: t("limit_delete"), onclick: function () {
        ask({ kind: "dropLimit", id: id }).then(function (o) { if (o.result === "done") { drafts["limit-" + id] = null; note = null; go("#/"); } });
      } })));
    return out;
  }

  // From, to and the days: shared by a limit's closed hours and the working hours.
  function hoursFields(name, d) {
    return [
      h("div", { class: "inline" },
        h("label", { for: name + "-from", text: t("limit_from") }),
        h("input", { type: "time", id: name + "-from", value: clock(d.from), oninput: function (e) { d.from = minutesOf(e.target.value); } }),
        h("label", { for: name + "-to", text: t("limit_to") }),
        h("input", { type: "time", id: name + "-to", value: clock(d.to), oninput: function (e) { d.to = minutesOf(e.target.value); } })),
      h("div", { class: "hint" }),
      stops(name + "-day", [1, 2, 3, 4, 5, 6, 0], d.days, function (v) { return STRINGS[lang].days_short[v]; }, function (v, on) {
        d.days = on ? d.days | (1 << v) : d.days & ~(1 << v);
      }, true),
    ];
  }

  // ---- Safe search, short videos, working hours ----

  function safePage() {
    var s = state, out = [top(t("safe_title")), h("p", { class: "about", text: t("safe_about") })];
    var off = s.pending.filter(function (p) { return p.change.kind === "safe"; })[0];
    out.push(h("section", { class: "panel flush" }, h("div", { class: "row static" },
      h("div", { class: "grow" },
        h("label", { class: "name", for: "safe-on", text: t("safe_switch") }),
        h("div", { class: "sub" + (off ? " wait num" : ""), text: off ? t("safe_leaving", left(off.left, off.held)) : t("safe_switch_about", period(s.waitHours)) })),
      off ? h("button", { class: "btn small", text: t("withdraw"), onclick: function () { withdraw(off.token); } }) : null,
      toggle("safe-on", s.safe.on, function (e) { ask({ kind: "safe", on: e.target.checked }); }, t("safe_switch")))));
    out.push(noteLine());
    var how = s.safeState ? s.safeState.state : (s.safe.on ? "unknown" : "off");
    out.push(h("div", { class: "label", text: t("safe_state_title") }));
    out.push(h("section", { class: "panel" + (how === "unreachable" || how === "taken" ? " off" : "") },
      h("p", { text: t("safe_state_" + how) }),
      s.safeState && s.safeState.detail ? h("p", { class: "about", dir: "ltr", text: s.safeState.detail }) : null));
    out.push(h("p", { class: "about", text: t("safe_notes") }));
    return out;
  }

  function feedPage() {
    var s = state, out = [top(t("feed_title")), h("p", { class: "about", text: t("feed_about") })];
    var waiting = s.pending.filter(function (p) { return p.change.kind === "feed"; })[0];
    var limited = s.feed.limit != null;
    out.push(h("section", { class: "panel flush" }, h("div", { class: "row static" },
      h("div", { class: "grow" },
        h("label", { class: "name", for: "feed-on", text: t("feed_switch") }),
        h("div", { class: "sub num", text: limited ? t("feed_used", s.feed.used, s.feed.limit) : t("feed_switch_about", period(s.waitHours)) })),
      toggle("feed-on", limited, function (e) { ask({ kind: "feed", swipes: e.target.checked ? 20 : null }); }, t("feed_switch")))));
    if (limited) out.push(h("section", { class: "panel" },
      h("p", { class: "about", text: t("feed_per_day") + " · " + t("feed_switch_about", period(s.waitHours)) }),
      stops("feed", [0, 5, 10, 20, 30, 50], s.feed.limit, String, function (v) { ask({ kind: "feed", swipes: v }); })));
    if (waiting) out.push(h("div", { class: "btns" },
      h("span", { class: "note wait num", text: describe(waiting.change) + " · " + t("waiting_in", left(waiting.left, waiting.held)) }),
      h("button", { class: "btn small", text: t("withdraw"), onclick: function () { withdraw(waiting.token); } })));
    else out.push(noteLine());
    out.push(h("div", { class: "label", text: t("feed_where") }));
    out.push(h("section", { class: "panel" }, h("p", { text: t("feed_where_web") }), h("p", { class: "about", text: t("feed_where_not") })));
    return out;
  }

  function workPage() {
    var s = state, out = [top(t("work_title")), h("p", { class: "about", text: t("work_about") })];
    var d = drafts.work || (drafts.work = s.work
      ? { on: true, from: s.work.from, to: s.work.to, days: s.work.days }
      : { on: false, from: 540, to: 1020, days: 62 });
    var waiting = s.pending.filter(function (p) { return p.change.kind === "work"; })[0];
    if (s.working) out.push(h("p", { class: "note wait", text: t("work_now", s.workingUntil || "") }));
    out.push(h("section", { class: "panel form" },
      h("div", { class: "inline" },
        h("label", { class: "title", for: "work-on", text: t("work_switch") }),
        toggle("work-on", d.on, function (e) { d.on = e.target.checked; draw(true); }, t("work_switch"))),
      d.on ? hoursFields("work", d) : null));
    if (waiting) out.push(h("div", { class: "btns" },
      h("span", { class: "note wait num", text: describe(waiting.change) + " · " + t("waiting_in", left(waiting.left, waiting.held)) }),
      h("button", { class: "btn small", text: t("withdraw"), onclick: function () { withdraw(waiting.token); } })));
    else out.push(noteLine());
    out.push(h("div", { class: "btns" }, h("button", { class: "btn fill", text: t("save"), onclick: function () {
      ask({ kind: "work", hours: d.on ? { from: d.from, to: d.to, days: d.days } : null }).then(function (o) {
        if (o.result === "done") { drafts.work = null; note = { text: t("limit_saved") }; draw(true); }
      });
    } })));
    return out;
  }

  // ---- Drawing ----

  function message(title, body) {
    return [h("div", { class: "top" }, h("div", { class: "brand" }, icon("shield"), h("span", { text: t("app") }))),
      h("div", { class: "center" }, h("h2", { text: title }), h("p", { text: body }))];
  }

  function page() {
    if (!key) return message(t("no_key_title"), t("no_key_body"));
    if (!state) return lost ? message(t("lost_title"), t("lost_body")) : [];
    var parts = route.split("/").filter(Boolean).map(decodeURIComponent);
    switch (parts[0]) {
      case "list": if (LISTS[parts[1]]) return listPage(parts[1]); break;
      case "remove": if (target) return removalPage(target.list, target.value); break;
      case "forever": if (target) return foreverPage(target.list, target.value); break;
      case "limit": if (parts[1]) return limitPage(parts[1]); break;
      case "waiting": return waitingPage();
      case "locking": return lockingPage();
      case "safe": return safePage();
      case "feed": return feedPage();
      case "work": return workPage();
    }
    return home();
  }

  // What the page is drawn from, with the waits rounded to what is shown of them, so that
  // it is drawn again only when it would look different.
  function viewKey() {
    return JSON.stringify([route, lang, lost, key != null, state, Math.floor(Date.now() / 30000)], function (k, v) {
      return k === "shownLeft" || k === "left" || k === "leaving" ? Math.ceil(v / 60000) : v;
    });
  }

  function draw(force) {
    var now = location.hash.replace(/^#/, "");
    if (now !== route) {
      route = now;
      if (!keepNote) note = null;
      keepNote = false;
      picker = null;
      confirmLock = false;
      if (route !== "/remove") { removal = null; drafts.removal = null; }
      if (route !== "/forever") drafts.forever = null;
      if (route !== "/remove" && route !== "/forever") target = null;
      if (route.indexOf("/limit/") !== 0) Object.keys(drafts).forEach(function (k) { if (k.indexOf("limit-") === 0) drafts[k] = null; });
      if (route !== "/work") drafts.work = null;
      force = true;
      window.scrollTo(0, 0);
    }
    var k = viewKey();
    if (!force && (k === shownKey || pointerDown)) return;
    shownKey = k;
    document.documentElement.lang = lang;
    document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
    document.title = t("app");

    // The box being typed in keeps its place and its caret across the redraw.
    var active = document.activeElement, focus = active && active.id ? { id: active.id, start: null, end: null } : null;
    if (focus) try { focus.start = active.selectionStart; focus.end = active.selectionEnd; } catch (e) { }
    var content = page();
    while (app.firstChild) app.removeChild(app.firstChild);
    add(app, content);
    if (focus) {
      var again = document.getElementById(focus.id);
      if (again) {
        again.focus();
        if (focus.start != null) try { again.setSelectionRange(focus.start, focus.end); } catch (e) { }
      }
    }
  }

  // The hold on the removal page counts down by itself, without the page being drawn again.
  function tick() {
    if (!removal || !removal.ticket || route !== "/remove") return;
    var seconds = Math.max(0, Math.ceil((removal.ends - Date.now()) / 1000));
    var leftLine = document.getElementById("removal-left"), ring = document.getElementById("removal-ring"), confirm = document.getElementById("removal-confirm");
    if (!leftLine || !ring || !confirm) return;
    var around = 2 * Math.PI * 21;
    ring.style.strokeDashoffset = String(around * (1 - seconds / state.pause));
    leftLine.textContent = seconds > 0 ? t("removal_pause", seconds) : t("removal_ready");
    var phrase = lang === "ar" ? state.phraseAr : state.phraseEn;
    var typed = drafts.removal ? drafts.removal.typed : "";
    confirm.disabled = !(seconds === 0 && same(typed, phrase));
  }

  // ---- Starting ----

  function start() {
    var m = /[#&]k=([A-Za-z0-9_-]+)/.exec(location.hash);
    if (m) {
      key = m[1];
      try { sessionStorage.setItem("safeguard-key", key); } catch (e) { }
      history.replaceState(null, "", location.pathname + "#/");
    } else {
      try { key = sessionStorage.getItem("safeguard-key"); } catch (e) { }
    }
    lang = /^ar/i.test(navigator.language || "") ? "ar" : "en";
    window.addEventListener("hashchange", function () { draw(); });
    window.addEventListener("pointerdown", function () { pointerDown = true; });
    window.addEventListener("pointerup", function () { pointerDown = false; });
    window.addEventListener("pointercancel", function () { pointerDown = false; });
    // Left for another tab or window, what was shown goes out of sight again.
    document.addEventListener("visibilitychange", function () { if (!document.hidden) refresh(); });
    refresh(true);
    setInterval(function () { if (!document.hidden) refresh(); }, 2000);
    setInterval(tick, 250);
  }

  start();
})();
