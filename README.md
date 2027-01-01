# E.V

E.V is an Android voice agent. You speak a command, and the phone does it for you.

Package: `com.ev` · Android 8.0+ (minSdk 26, targetSdk 35) · Kotlin, no third-party runtime libraries.

## Quick Start

> **Compatibility note:** These steps are written for **modern and semi-modern phones** (tested on Samsung/Android devices). **Older phones are untested** — the menus may look a little different, or you may not see the "Restricted setting" prompt at all.

### 1. Temporarily turn off Play Protect so Android lets you install E.V
Because E.V is a sideloaded app signed with a debug key (and asks for screen-control permissions), Google Play Protect will usually block it.

1. Open the **Google Play Store**.
2. Tap your **profile picture** in the top-right corner.
3. Tap **Play Protect**, then tap the **gear icon** (⚙️) in the top-right corner.
4. Turn **off** *Scan apps with Play Protect*.
5. Download and install the APK from the [latest release](https://github.com/daoriginalblint-hash/E.V/releases/latest).

*(Only do this for APKs you built yourself or downloaded from this repo. You can turn Play Protect back on once everything is set up.)*

### 2. Turn on Accessibility (yes, there's a slightly silly detour)
E.V needs Accessibility permission so it can read the screen and tap things for you.

1. Open **E.V** and tap the **Enable** button for Accessibility — it will jump straight to your phone's Accessibility settings page.
2. **Don't skip this step!** Try turning E.V on right there by tapping the **grayed-out E.V icon** *without* going to Apps first.
   - Android will block it and pop up a message saying it is a **"Restricted setting"**.
   - *(Yes, this is annoying — thank Samsung/Android's extra security! Tapping it once is required to make the unlock option appear in the next step.)*
3. Now open **Settings → Apps → E.V**.
4. Tap the **three dots (⋮)** in the top-right corner.
5. Tap **Allow restricted settings** (enter your PIN or fingerprint if asked).
6. Head back to **Settings → Accessibility → Installed apps → E.V** and switch it **on**.

### 3. Finish up
- Allow **microphone** access (and **notification access** if you want messages read aloud).
- Paste your **Gemini API key** in E.V and save it.
- Tap the E.V dot and start talking!

## Features

- **Local commands** — volume, brightness, flashlight, screenshot, timer, alarm, lock, scroll, back, home, and opening apps run on the phone without a model call.
- **Vision-free app skills** — fixed recipes for WhatsApp, Messages, Google Maps, Gmail, Samsung Notes, Spotify, Dialer, Contacts, Calendar, and Settings handle common requests (send a message, start navigation, write a note, dial a number) using labels and Android intents instead of screenshots. The same recipes are included in Gemini's prompt for longer requests.
- **General tasks** — longer requests go to Gemini as a streaming loop: the screen is described as a numbered list of labels and text (with password contents stripped), and each one-line action from the model executes as it arrives. Screens with too few labels can trigger a screenshot.
- **Notifications** — reads new notifications aloud and can reply after reading the draft answer back and getting a confirmation.
- **Game mode** — direction words map to swipes, with four words trained from your own voice for fast recognition.
- **Memory and learning** — records how a task was done and reuses the steps on later runs.
- **Keyword macros** — define a phrase such as `morning routine | check the weather`, then say the keyword to replay the learned steps without a Gemini call and hear the result.
- **Scheduled tasks** — phrases like "every day at 8 check the weather" or "in 10 minutes take a screenshot" fire through `AlarmManager`. The first run learns the steps with Gemini; later runs replay them without a model call and can send the result to yourself on WhatsApp.
- **Settings** — organized into four tabs (Setup, Automations, Privacy, Settings) with a setup checklist and a theme picker. Includes Gemini model, API key, app skills, macros, schedules, blocked apps, memory, voice training, and behavior toggles.
- **Themes** — seven palettes (Midnight, Daylight, Pure black, Sunset, Forest, Lavender, Ocean) plus System (auto), applied to the settings screen and the on-screen status strip, trail, target ring, and Yes/No buttons. The pointer is a small red dot.

## How it works

`AgentService` is the accessibility service and runtime entrypoint. It wires together:

- `Voice.kt`, `Mic.kt`, `core/Ears.kt` — speech recognition, pause detection, and speech output.
- `core/Commands.kt`, `core/Words.kt` — local commands and game-word matching.
- `core/Skills.kt` — vision-free app recipes, parsed before falling back to Gemini.
- `Eyes.kt`, `core/Screen.kt` — turns the accessibility node tree into a numbered screen description.
- `Prompts.kt`, `Brain.kt`, `core/Protocol.kt`, `Agent.kt` — Gemini prompt, streaming SSE call, one-line action protocol, and the execution loop.
- `Hands.kt`, `Phone.kt`, `Inbox.kt`, `Overlay.kt` — gestures, device controls, notifications, and the on-screen control bar.
- `core/Schedule.kt`, `Scheduler.kt`, `core/Macros.kt`, `MacroStore.kt`, `Memory.kt` — parsing, alarms, encrypted macro storage, and learned steps.
- `Blocklist.kt`, `Guard.kt`, `core/Risk.kt`, `Vault.kt` — blocked-app enforcement, risky-action checks, and Android Keystore encryption.

Short commands and app skills stay entirely on-device; everything else is handled by `Agent`'s streaming loop, where each protocol line runs as it arrives.

## Install and setup

Download `app-demo.apk` from the [latest release](https://github.com/daoriginalblint-hash/E.V/releases/latest), or build it yourself below.

> **Warning:** E.V asks for privileged permissions — Accessibility (screen reading and taps) and Notification Listener — and is signed with a debug key in the demo build. Google Play Protect may block the install or automatically turn these permissions off. If that happens, you may need to disable Play Protect scanning (Play Store → Profile → Play Protect → Settings) temporarily to install and keep E.V working. Only do this for an APK you built yourself or downloaded from this repository, and re-enable scanning once you're done.

1. Allow microphone access.
2. Enable E.V under Settings → Accessibility → Installed apps (screen control).
3. Enable notification access if you want notifications read aloud.
4. Open E.V, paste a Gemini API key from Google AI Studio, and save it (`Config.MODELS` lists the supported models).
5. Optionally add blocked apps under "Blocked apps".
6. Tap the E.V overlay control and start talking.

## Build and test

With JDK 17 and Android SDK platform 35 / build-tools 35.0.0:

```sh
./gradlew assembleDemo
adb install app/build/outputs/apk/demo/app-demo.apk
./gradlew testDebugUnitTest
```

`demo` is full speed with the `TestReceiver` hooks enabled; `debug` is slower, and `release` has no test hooks and requires your own signing key. Building entirely on an Android device in Termux (aarch64) is documented in [TERMUX_BUILD.md](TERMUX_BUILD.md).

Demo/debug builds accept typed commands over adb:

```sh
adb shell am broadcast -n com.ev/.TestReceiver --es say "'open the calculator'"
```

## Privacy and safety

- With your own API key, Gemini receives the spoken command, the visible screen's text and labels, an optional screenshot when labels are insufficient, and relevant saved notes. Password-field contents are omitted from the screen text.
- Speech-to-text uses Android's speech recognizer; on-device recognition is used when available, otherwise Android may send audio to its recognizer provider.
- The API key, keyword macros, and blocklist are stored encrypted with an Android Keystore key; there is no analytics.
- Risky buttons (send, pay, buy, delete, call, share, install) require a spoken confirmation, checked on-device rather than in the prompt.
- Blocked apps cannot be opened, read, tapped, or typed into — even when you open them yourself — and the blocklist is checked before every screen read and gesture.
- A task is capped at 30 steps and stops immediately on "stop" or a screen touch. On a locked screen only harmless actions (flashlight, volume, time, battery) are allowed.

English-only; several commands and labels assume Samsung apps. MIT licence, see [LICENSE](LICENSE).
