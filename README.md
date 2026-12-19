# SkyDive AI — Autonomous Android Mission Hub

**SkyDive AI** is a native Android app (Kotlin + Jetpack Compose + Material 3) that lets you store **all your AI API keys** in one encrypted vault, **automatically choose the best AI model for each mission**, load custom **Skills & Tools**, and launch **SkyDive Mode** to control your phone hands-free.

## Features

- **API Vault (Encrypted with Android Keystore AES-256-GCM)**
  - Preconfigured presets for **Google Gemini**, **OpenAI**, **Anthropic Claude**, **OpenRouter**, **Groq**, **DeepSeek**, **Mistral**, **xAI (Grok)**, **Together AI**, **Perplexity**, **Ollama / Local**, and **Custom OpenAI-Compatible Endpoints**.
  - Add unlimited providers & API keys, test latency live, auto-sync available `/models`, or manually pin/register any model with capability tags.
- **Smart AI Mission Router**
  - Automatically classifies every mission (*SkyDive Phone Control, Coding, Research, Reasoning, Tools, Creative, Quick Q&A*) and scores every enabled model across your configured APIs.
  - Strategies: **Auto Best Match**, **Fastest**, **Lowest Cost**, **Max Intelligence**, or **Manual Lock**.
  - Shows a live Auto-Pick preview pill as you type and full decision badge on every reply.
- **Arsenal (Skills & Tools)**
  - **Skills**: Markdown instruction packs with trigger keywords that auto-attach to matching missions. Create, edit, toggle, or paste/import `SKILL.md` with YAML frontmatter.
  - **Tools**: 14 built-in native Android tools (`phone_open_app`, `phone_intent`, `phone_screen_read`, `phone_tap`, `phone_type`, `phone_scroll`, `phone_nav`, `device_status`, `http_request`, `memory_save`, `memory_search`, `calculator`, `clipboard_get`, `clipboard_set`) **plus** unlimited custom REST/Webhook API tools with encrypted secrets and OpenAI/MCP JSON bulk import.
  - Built-in **Live Tool Tester** to execute and inspect any tool response right inside the app.
- **SkyDive Mode (Autonomous Phone Autopilot)**
  - Voice (`SpeechRecognizer`) or text commands executed via a **Sense → Think → Safety Guard → Act → Verify** loop powered by Android `AccessibilityService`.
  - Draggable **Floating Pill Overlay** with live step counter and instant **STOP** button over other apps.
  - Persistent Foreground Service notification with **Emergency Stop** action.
  - **Safety Gate** pauses before sensitive keywords (e.g. *pay, buy, delete, send message, transfer*) and asks Approve / Block.
  - **Dry-Run Simulation** toggle to test plans safely without tapping the screen.
- **Obsidian Command Deck UI**
  - Crisp dark-mode Material 3 command deck with floating glassmorphic navigation dock (and optional Light Mode in Settings).
  - Full workspace JSON export/import (raw API keys are intentionally excluded from exports for safety).

## Opening & Building the APK

1. Open `SkyDiveAI` in **Android Studio** (or build via Gradle CLI once JDK 17/21 and Android SDK 35 are installed).
2. Let Gradle sync (`AGP 8.7.3`, `Kotlin 2.0.21`, `Compose BOM 2024.12.01`).
3. Run on a device/emulator (`minSdk 26`, `targetSdk 35`) or execute:
   ```powershell
   gradle assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Setting Up SkyDive on Your Phone

1. Go to **Vault** and add at least one API key (Gemini, OpenAI, Claude, OpenRouter, Groq, DeepSeek, or custom URL). Tap **Test**.
2. Go to **SkyDive** and enable:
   - **Accessibility Service** → *SkyDive AI Autopilot*
   - **Floating Pill Overlay** (optional, for the draggable Stop pill)
   - **Microphone** (for voice commands)
   - **Notifications** (for the persistent Stop notification)
3. Start with **Dry-Run Simulation** ON to preview actions, then turn it OFF for real phone control.
