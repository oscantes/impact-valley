# Impact Valley Web — Local Preview & Hosting Guide

Impact Valley Web compiles the shared pure-Java simulation, 3D WebGL 2 renderer, 2D HUD, and real-time stereo audio synthesizer into a self-contained static site (`dist/web/` and `docs/`).

## Build and Preview Locally

From the project root on Windows (with JDK 21 installed):

```powershell
powershell -ExecutionPolicy Bypass -File .\build_web.ps1 -PublishDocs
powershell -ExecutionPolicy Bypass -File .\serve_web.ps1
```

Then open `http://127.0.0.1:8765/` in Chrome, Edge, Firefox, or Safari.

> `build_web.ps1` automatically downloads TeaVM 0.14.1 JARs into `tools/teavm/` (gitignored) on first run, compiles all shared Java + web host classes into `dist/web/app.js`, and with `-PublishDocs` syncs the ready-to-host static bundle to `docs/`.

---

## Option 1: Host on GitHub Pages (Recommended)

Everything needed for GitHub Pages is already generated in `docs/` (`index.html`, `app.js`, `audio-worklet.js`, `favicon.svg`, `.nojekyll`) along with `.github/workflows/deploy-pages.yml`.

### Quickest Setup (Deploy directly from `docs/`)
1. Create a new GitHub repository (e.g. `impact-valley-web`) and push this project to `main`:
   ```powershell
   git add .
   git commit -m "Add Impact Valley WebGL 2 web app"
   git branch -M main
   git remote add origin https://github.com/<your-username>/<your-repo>.git
   git push -u origin main
   ```
2. Open your repository on GitHub → **Settings** → **Pages**.
3. Under **Build and deployment**:
   - **Option A (Simplest):** Set **Source** to **Deploy from a branch**, Branch: **`main`**, Folder: **`/docs`**, and click **Save**.
   - **Option B (GitHub Actions):** Set **Source** to **GitHub Actions** — the included `.github/workflows/deploy-pages.yml` workflow will automatically publish `docs/` on every push to `main`.
4. After ~1 minute, your game will be live over HTTPS at:
   `https://<your-username>.github.io/<your-repo>/`

### Updating the Live Web App Later
Whenever you change physics, vehicles, UI, or rendering:
```powershell
powershell -ExecutionPolicy Bypass -File .\build_web.ps1 -PublishDocs
git add docs
git commit -m "Update web build"
git push
```

---

## Option 2: Embed on Google Sites

Google Sites does not host standalone multi-file JavaScript / `AudioWorklet` bundles directly, because Google Sites' "Embed Code" sandbox restricts external scripts and worklets.

Instead, host the static bundle on **GitHub Pages** first (free, HTTPS, full WebGL 2 & `AudioWorklet` support), and then embed it cleanly in Google Sites:
1. Open your Google Site in edit mode.
2. Click **Insert** → **Embed** → **By URL**.
3. Paste your GitHub Pages URL (`https://<your-username>.github.io/<your-repo>/`).
4. Choose **Whole page** and resize the embed frame to fill the page width (16:9 landscape works best).
5. Publish your Google Site. Players can also click the **FULLSCREEN** button on the game's main menu (or press **F**) to play full screen.

## Controls (Web)
- **Drive:** `W` / `A` / `S` / `D` or Arrow keys (or on-screen touch pedals/steering)
- **Handbrake:** `Space`
- **Sequential Shift (Manual mode):** `Q` (down) / `E` (up)
- **Camera:** `C` (cycle Chase, Hood, Driver Cockpit, Orbit, Cinematic) · `V` (reset view) · drag screen to orbit
- **Reset / Repair:** `R` (reset car) · `T` (repair car)
- **Pause / Back:** `P` or `Esc`
- **Fullscreen:** `F` or **FULLSCREEN** button on the main menu

## Multiplayer (Serverless WebRTC P2P)
- Click **MULTIPLAYER** (bottom-right on menus, or mid-right while driving) to set your driver name and either **CREATE ROOM** or enter a 4-character code to **JOIN ROOM**.
- Up to **8 drivers** per room connect peer-to-peer via WebRTC (`peerjs.min.js` + Google/Cloudflare STUN) — zero backend server required.
- Click **COPY INVITE LINK** to share a direct `?room=XXXX` URL with friends.
- Features synced in real time: 3D vehicle pose (position, pitch, roll, steering, wheels), car model & paint, headlights/brake lights, damage/detached bumpers & wheels, player-to-player crash physics, floating nameplates, lime minimap beacons, stereo engine pass-by audio, host weather/time-of-day sync, optional AI traffic toggle, and 1-click **WARP** to regroup behind any player.
