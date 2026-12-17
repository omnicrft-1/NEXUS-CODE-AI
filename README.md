# NEXUS-CODE-AI

Version 2.0 — zero-placeholder Android AI Workstation with a GitHub serverless backend.

## Tabs
1. **Inspector** — offline APK/ZIP/Unity source inspection; noise-filtered (Android `android.com` URLs and `res/*.xml` system resources excluded), reports real external endpoints, hardcoded secrets, `.dex`/`.so` native libs, and Unity/Unreal/Godot engine assets.
2. **AI Studio** — real asynchronous `HttpURLConnection` POST to your configured OpenAI-compatible endpoint (`base_url`, `model_name`, `api_key`), temperature 0.2, full error diagnostics, expanded engine selector (Android Java/Kotlin/XML, Website/PWA, Roblox Luau + ForgeGUI MCP, Unity C# + MCP, Unreal C++/Blueprints, Godot GDScript, n8n/OpenClaw/Hermes), plus Copy/Share Code.
3. **UI Builder** — live visual preview (Button, TextView, EditText, LinearLayout render instantly) alongside generated XML; custom vector launcher icon (`res/drawable/ic_launcher_foreground.xml`, `mipmap-anydpi-v26/ic_launcher.xml`).
4. **Server/API** — "Sync Skills & Config from GitHub" fetches `config/remote-config.json` and `skills/skills.json` directly from `raw.githubusercontent.com` (zero server cost, OTA updates for ads and AI skills).

## Version
`app/build.gradle`: `versionCode 2`, `versionName "2.0.0"`. GitHub Actions builds the APK on push to `main`.