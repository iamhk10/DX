# GlassDepth v2.0 (Glass Widgets + DepthX Studio)

Free, offline, ad-free Android app (Kotlin, Android 12+) rebuilt with an AMOLED dark glass UI, standalone Glass Widgets (no KWGT required), and a full-screen DepthX Live Wallpaper Studio.

## What's New in v2.0

1. **AMOLED Dark 3-Tab UI (`SETTINGS` · `WIDGETS` · `WALLPAPERS`)**
   - Pitch-black `#08080A` dark theme with purple `#7C5CFF` active pill navigation and frosted dark cards.
   - Live widget search bar, circular wallpaper category filters, and global color/transparency settings.
2. **8 Standalone Glass Widgets (No KWGT Needed)**
   - **Glass Digital Clock** (bold wide 4×2 & two-tone stacked split 2×2)
   - **Glass Analog Clock** (crisp dark glass dial with 60 ticks & native ticking hands)
   - **Glass Date & Day** (calendar tile)
   - **Glass Segmented Battery** ("Standard Level" + 5 vertical capsule segments + live %)
   - **Glass Search & Lens Pill** (quick web search & camera lens bar)
   - **Glass Custom Apps Dock** (5 vibrant circular quick-launch buttons)
   - **Glass Motivation Quote** (bold poster typography, tap on home screen to cycle quotes)
   - **Glass Quick Note** (ruled dark glass note card with in-app note editor)
3. **DepthX Live Wallpaper Studio (`DepthStudioActivity`)**
   - 12 built-in procedural wallpapers across **Depth**, **Abstract**, **Stock**, and **Glass** categories — including 6 Depth presets with built-in foreground cutouts that work out-of-the-box.
   - **5 Depth Clock Typography Styles**: Tall Fade (`0230`), Stacked Split (`02` / `30`), Bold Poster, Retro Outline, and Frosted Glass Card.
   - Customizable clock colors, date formats (`31 Jan 2026`, `31/01/2026`, `FRIDAY, JAN 31`, Hidden), clock height, scale, and 3D gyro parallax tilt.
   - Pick any custom photo from your gallery for on-device ML Kit subject cutout depth.
4. **Global Glass & Color Settings**
   - Real-Time Updates toggle, 7 global accent color swatches, Transparent Color (wallpaper-matched blurred glass) toggle, Blur / Frost / Corner Radius sliders, Reset & Save.

## Build APK

### A) Android Studio
1. Open this folder in Android Studio (`File > Open`) and let Gradle sync finish.
2. Connect an Android 12+ phone (API 31+) and click **Run**, or use `Build > Build APK(s)`.

### B) GitHub Actions (No PC Setup)
1. Push this folder to a GitHub repository (`main` branch).
2. Open **Actions > Build APK > Run workflow** and download the `GlassDepth-apk` artifact.
