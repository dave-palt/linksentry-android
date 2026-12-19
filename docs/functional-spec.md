# Functional Spec

## Flows

### F0 — Try a sample (demo)

The manual-inspect entry screen offers curated sample links ("Tracked
shopping link", "Shortened link", "Phishing-style link") as one-tap chips.
Tapping one inspects that URL through the REAL analyzer — the screen is
identical to inspecting the same link for real, so a newcomer can explore
LinkSentry without a link at hand or any default-browser setup. No network,
no faked results; `DemoLinksTest` pins each sample to its advertised
verdict so the demo cannot silently rot.

### F0b — Guided demo tour

First Inspect open (seen-flag in DataStore) starts a scripted spotlight
tour over the hero card: verdict → URL breakdown → cleanup → open-cleaned
switch → handler list. The scrim is draw-only (taps inside the cut-out
reach the card), the breakdown auto-expands once per step as a nudge —
the user's own taps always win — and every demo action is sandboxed: demo
links are never recorded to history, and "would open" notices replace
real launches. Replay anytime from Settings → "Replay intro tour".
First History open shows fake rows under a dismissible "Demo — sample
history" banner; Settings shows a one-time tip.

### F1 — Intercept (default browser)
User taps an http/https link anywhere in the OS → LinkSentry opens
(singleTop) on Inspect. Nothing is fetched. The screen paints in two
phases: the analysis (host headline, full raw URL, verdict card, signal
list, URL breakdown) appears immediately — pure local computation — while
the handler list shows a brief "Finding apps…" indicator until
PackageManager resolution lands (the all-apps list is preloaded at
process start and cached, so the indicator normally appears only on a
cold first inspect). If the link arrives while the app is
open, `onNewIntent` re-runs inspection.

Opening the link through any handler **closes LinkSentry automatically**
(once the launch succeeds and history/usage writes have landed — the user
lands straight in the chosen app, with no LinkSentry task left in
recents). The behavior is governed by the **"Close after opening"**
setting (Settings, default on); turning it off keeps LinkSentry open
behind the chosen app — in that mode an opened link that was **saved to
history** is cleared from the inspect screen as the app loses focus
(it's recoverable from History), so returning to LinkSentry never shows
the last opened link. Opened links that were NOT saved (demo links,
per-link "Keep out of history" exclusions, or history recording turned
off) stay on screen — nothing would remain of them otherwise. A
danger-red **Clear & close** button (top-right
of the inspect screen, hidden during the guided tour) drops the
inspected link and finishes the activity regardless of that setting —
it's an explicit exit — returning the user to whatever they were doing
before the link opened LinkSentry.

### F2 — Cleanup & dispatch
The inspect screen leads with a merged hero card ("You are about to open"):
host headline, editable raw URL, collapsible **URL breakdown** (whole-row
clickable section: scheme/host/path/query params with per-param Keep/Remove,
default-behavior labels, "Always remove" for unknown params; scheme/host/port
rows are risk-colored from the analyzer's own signals — https green, http
amber, IP-literal red, shortener amber, odd port amber), and a "Will open"
preview showing the exact effective URL (raw or cleaned) under a row of
three aligned inline toggles: **Open cleaned link**, **Enforce HTTPS**
(http links only — upgrades the URL before opening) and **Keep out of
history** (per-link opt-out; demo links are pre-checked and locked).
Copy URL / Copy cleaned URL / Share / **Open in custom tab** ride the
handler list as pseudo
entries (distinct icons). "Open in custom tab" launches the URL as a themed
custom tab in the provider browser chosen under Settings → "Custom tab
browser" (default: the top-ranked browser); launches stay **explicit**
(component set — never an implicit VIEW, which would loop back into
LinkSentry), and browsers without custom-tab support just open a normal
tab. Tapping a handler opens that app via an
**explicit** intent (component set), then closes LinkSentry (see F1).
DANGER links hide the handler
list behind the danger gate (F6). The "Open with" header row carries
"Reset app order" right-aligned in danger-red (hidden while the search
field has input). Below the label, an always-present bordered search
field ("Can't see an app? Search all apps" as placeholder) filters the
SAME list — current handlers (ranked order, pseudo entries excluded)
plus every other launchable app — from the first typed character
(whitespace trimmed); blank input keeps the default ranked list.

### F3 — Danger gate
Links whose worst signal is DANGER replace the handler list with a red
confirmation card. "Proceed" stores a per-signal-set override; "Trust this
site" stores a per-host override — either can be revoked later (in-link or in
Settings). While gated, the last-app icon in History is disabled.

### F4 — Manual inspect
Launcher entry opens the Inspect tab in Manual mode: text field + role
banner ("Set as default browser" → system Default apps screen) when LinkSentry
isn't the default browser. Below the field, one-tap sample chips (F0).

### F5 — History
Every URL is recorded **once** (unique on URL): re-inspects refresh severity,
opens bump `openCount` + last-opened timestamp and record the handler app;
copy/share update the last action without touching the count. Links opted
out via **Keep out of history** (and demo links always) are never recorded.
List shows newest first (cap 200 rows), tap to re-inspect, per-row delete,
**filter by URL/host content** with **Delete all found** (both confirmed),
plus Clear all with confirmation. Rows lead with the **last-handler icon** —
tap to re-open directly (disabled for DANGER links unless host/signal-set
whitelisted); `opened 3× · last opened 5m ago` when opened more than once.
Pruning by retention happens on write. First open shows a dismissible demo
banner with fake rows.

### F6 — Settings
- Default-browser status card + button to system Default apps settings.
- Record history toggle (default on).
- Retention: 1 / 7 / 30 days, or Forever (default 1 month).
- Theme: System / Light / Dark (default System).
- Handler layout: List / Grid.
- **Custom tab browser** — which browser provides "Open in custom tab"
  (default: Default browser). Browsers without custom-tab support fall back
  to a normal tab.
- **Custom tracking params** — teach LinkSentry your own params (comma or
  newline separated); they're stripped in the cleaned URL and flagged in the
  breakdown like built-in trackers. Managed under Settings.
- **Allowed dangerous links** — revoke stored danger-gate overrides.
- **Replay intro tour** — restarts the F0b spotlight tour on Inspect.
- The screen scrolls (bottom rows always reachable).

## Risk signals

| Signal | Severity | Trigger |
|---|---|---|
| Credentials in URL | DANGER | `user[:pass]@` present (everything before `@` is decoy) |
| Dangerous scheme | DANGER | `javascript:` `data:` `intent:` `file:` `content:` |
| Punycode host | DANGER | host label starting `xn--` |
| IP-literal host | WARN | IPv4/IPv6 host |
| Non-standard port | WARN | port ≠ scheme default |
| Shortener host | WARN | bit.ly, t.co, tinyurl.com, goo.gl, is.gd, ow.ly, buff.ly, cutt.ly, rebrand.ly, tiny.cc, linktr.ee (+subdomains) |
| Dotless host | WARN | host without a dot |
| Mixed-case host | INFO | raw host not lowercase |
| Explicit default port | INFO | `:80`/`:443` spelled out |
| Tracking params | INFO | `utm_*`, fbclid, gclid, mc_eid, mc_cid, ref, igshid, si |
| Very long URL | INFO | > 120 chars |
| Deep path | INFO | > 6 segments |

Verdict headline = worst severity. No signals → "No obvious red flags" with
explicit copy that this does NOT mean the link is safe.

Invalid input → "Not a valid URL" state; nothing opens.

## Privacy

- Zero permissions (not even INTERNET). No network stack in the app.
- History stored only in local Room DB; `allowBackup=false`.
