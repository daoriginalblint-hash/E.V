# E.V

A voice agent for Android. You talk to the phone, and it reads the screen and does the tapping, with Google Gemini deciding what to press.

I built it with Claude Code for a Forked Lab video, to see how close a phone app could get to OpenAI Skydive, which only runs on a computer:
[I Used Claude Code to Build My Own OpenAI Skydive for Android](https://youtu.be/Z3JEAhzbfSk)

## Read this first

This is an experiment, not a finished product.

- It has been tested on one phone, a Samsung Galaxy A55. On other phones some things will not work.
- It gets full control of the screen. It can open any app and press any button, and it still makes mistakes.
- There is no APK here on purpose. If you want to try it, read the code, build it yourself, and use a spare phone, not the one with your bank and your accounts on it.
- You use it at your own risk. I can't offer support.

## What it does

- Short commands run on the phone itself, with no AI involved: volume, brightness, flashlight, screenshot, timer, alarm, lock, open an app, scroll, back, home.
- App skills run common actions without a screenshot or a Gemini call: search by name, pick the first result, type and send in WhatsApp or Messages, start Google Maps navigation, search nearby places, dial a number, open a contact, write a note, and more.
- Anything longer goes to Gemini: "open Google Flights and find a flight from Berlin to Rome on Friday", "open my notes and write down buy flour".
- It reads new notifications out loud and can answer a message, after reading the answer back and hearing a yes.
- Game mode: left, right, up and down as swipes, with the four words learned from your own voice so they react fast.
- It remembers how a task was done and reuses the steps next time.
- You can schedule a task by time: "every day at 8 check the weather", "at 5 pm send me the news", "in 10 minutes take a screenshot". The first run uses Gemini to work out the steps; later runs replay those steps without calling Gemini and send the result to yourself on WhatsApp.
- You can give a task a keyword: "when I say morning routine do check the weather". Say the keyword later to replay the learned steps with no Gemini call and hear the result spoken back.
- All of it is configurable in the app: app skills on/off, keyword macros, and scheduled tasks are listed under their own headings in Settings, where you can add, run or delete them.
- English only.

## What leaves the phone

While a command for Gemini is running, the app sends these to the Google Gemini API, with your own API key:

- the words you said,
- the list of things on the screen: labels and text of the app in front, so also any messages, names or numbers that are visible,
- a screenshot, when the screen has too few labels to work from (games, photos, maps),
- notes it saved earlier that fit the request.

The content of password fields is left out of that list. A screenshot shows whatever is visible on the screen at that moment.

Speech is turned into text by Android's own speech recognizer. If the phone has no on-device recognizer for English, Android may send the audio to the recognizer's provider.

Stored on the phone, in the app's private folder: the API key (encrypted with the Android Keystore), the blocklist of forbidden app package names, the notes, your schedules and the steps learned for them, your keyword macros and their learned steps (encrypted with the Android Keystore), a log of your commands with timings, and the voice samples for the game words. Nothing is sent anywhere else, and there is no analytics.

## Blocked apps

Under "Blocked apps" in the app you can pick installed apps or type package names to forbid. A blocked app is never opened by voice, never read (screen text or screenshots), never tapped or typed into, and its notifications are ignored — even when you open that app yourself. The blocklist is checked before every screen read and every gesture, so it holds no matter what the model asks for.

## App skills

For the apps people use most, the phone has fixed recipes that use labels and Android intents instead of screenshots (no `LOOK`, no Gemini):

- **WhatsApp / Messages:** "send Anna a message on WhatsApp saying I'm late", "message Anna saying Hi", "open WhatsApp chat with Mom", "text Anna by SMS saying On my way" — type the name in the search bar, pick the first result, type the message, and press Send (the usual on-phone "Send it?" check still applies).
- **Google Maps:** "navigate to the airport", "walk to the station", "cycle to Central Park", "navigate by train to downtown", "navigate home", "show me the Eiffel Tower on maps", "find the nearest pharmacy" — starts turn-by-turn navigation directly or opens a place search, with no tapping through Maps.
- **Other apps:** "send an email to anna@example.com saying See you soon" (Gmail compose), "write down Buy milk" (Samsung Notes), "play lofi beats on Spotify", "dial 555 0100", "call 555 0100", "open the contact card for Anna", "check my calendar for today", "open the wifi settings".

The same recipes are also in Gemini's prompt, so longer requests in these apps use them first instead of screenshots. Under "App skills" in Settings you can switch them off, and see which apps have recipes.

## Keyword macros

Say "when I say morning routine do check the weather", "macro weather to check the weather", or add `keyword | what it should do` under "Keyword macros" in Settings. Then say just the keyword (or "run morning routine", or "morning routine macro") to run it.

The first time a keyword runs, Gemini works out the actions and the app saves the portable steps encrypted with the Android Keystore. Every later run replays those steps with no Gemini call and speaks the result back. Say "list macros", "cancel macro weather" or "cancel all macros" to manage them by voice; in Settings you can see each keyword's learned steps and last result, run it, or delete it. All the usual safety checks still apply.

## Scheduled tasks

Say "every day at 8 check the weather", "every Monday and Thursday at 5:30 ...", "at 5 pm ...", "tomorrow at 8:30 ...", or "in 10 minutes ...". Without am/pm, 1–7 mean pm and 8–11 mean am. Say "list schedules" or "cancel schedules" (or "cancel schedules for weather") to manage them, or use the "Scheduled tasks" section in Settings to see next run times and cancel individual jobs.

The first time a schedule fires, Gemini works out the actions and the app saves the portable steps. Every later fire replays those steps with no Gemini call and sends the result to the built-in WhatsApp "Message yourself" chat. The final Send tap is auto-approved for that chat only; the blocklist and all other safety checks still apply. WhatsApp must show the English "Message yourself" chat name, and the phone must be able to read the screen (Android blocks accessibility interaction while the lock screen is up).

## Safety checks, and their limits

What is built in:

- Before pressing a button labelled send, pay, buy, delete, call, share, install or similar, the phone asks and waits for a yes. This check runs on the phone, not in the prompt.
- It never types into a password field.
- It only opens `http` and `https` addresses.
- Saying "stop" or touching the screen stops it at once.
- On a locked phone it only does harmless things: flashlight, volume, time, battery.
- A task ends after 30 steps.
- Apps on your blocklist are refused, including while you use them yourself.

What is not covered:

- The check on risky buttons goes by the button's label and knows English labels only. A phone or app in another language, or a button with only an icon, gets no question.
- Web pages, messages and ads can contain text written to trick an AI. The prompt tells Gemini to treat everything on the screen as content, but that is not a guarantee.
- It obeys any voice the microphone picks up, including other people and audio from a speaker.
- Gemini can simply misread a screen and press the wrong thing.

## Build and install

You need Android Studio or JDK 17+ with the Android SDK (API 35), a phone with Android 11 or newer and USB debugging on, and a Gemini API key from Google AI Studio. You pay Google for what the app uses.

```
./gradlew assembleDemo
adb install app/build/outputs/apk/demo/app-demo.apk
```

`demo` is the build to use: full speed, with the test hook below. `debug` is the same but slower, and `release` has no test hook and needs your own signing key.

Then open E.V on the phone and go through the setup list:

1. Allow the microphone.
2. Turn on screen control (Settings, Accessibility, Installed apps, E.V).
3. Turn on notification access, if you want it to read messages.
4. Paste your Gemini API key and save it.
5. Add any apps you want to forbid under "Blocked apps".
6. Tap the E.V dot that now sits on top of the screen, and talk.

## How it works

| File | Job |
|---|---|
| `Voice.kt`, `Mic.kt` | Microphone, speech recognizer, talking back |
| `core/Ears.kt` | Decides when a sentence is finished |
| `core/Commands.kt` | The short commands the phone does by itself |
| `core/Words.kt` | The four game words, matched by sound |
| `Eyes.kt`, `core/Screen.kt` | Reads the screen as a numbered list of buttons and fields |
| `Prompts.kt`, `Brain.kt` | The prompt and the streaming call to Gemini |
| `core/Protocol.kt` | One line from Gemini is one action |
| `core/Skills.kt` | Vision-free recipes for common apps |
| `core/Schedule.kt`, `core/Macros.kt` | Time parsing, keyword parsing, portable step cleaning |
| `Scheduler.kt`, `MacroStore.kt`, `Vault.kt` | Timed alarms, encrypted keyword macros, Keystore AES/GCM |
| `Agent.kt` | The loop: screen to Gemini, actions back, repeat until done |
| `Hands.kt` | Taps, swipes and typing through the accessibility service |
| `core/Risk.kt` | The check before risky buttons |
| `Blocklist.kt`, `Guard.kt` | Forbidden apps and the gate before every screen read or gesture |
| `Phone.kt`, `Inbox.kt` | Volume, light, timers, notifications |
| `Overlay.kt` | The bar and pointer drawn over other apps |

The speed comes from three things: the screen goes to Gemini as text instead of a picture, Gemini answers with one action per line and the first line runs while the rest is still being written, and the simple commands skip Gemini completely.

Tests for everything in `core/` run without a phone:

```
./gradlew testDebugUnitTest
```

Test builds also take typed commands from a computer, so you can try things without talking:

```
adb shell am broadcast -n com.forkedlab.ev/.TestReceiver --es say "'open the calculator'"
```

## Known limits

- Some commands expect Samsung's apps and labels (Samsung Notes, the camera's "Take picture" button, the side button setup).
- Links open in Chrome.
- The prompt has a ready recipe for Google Flights, because that was the demo in the video. Other sites work less smoothly.
- The model names in `Config.kt` and the API version in `Brain.kt` are the ones from December 2026.

## Credits and licence

Some ideas come from two open source projects. From [Freefall](https://github.com/walidboulanouar/freefall): one action per line, running the first action while the rest is still being written, and checking a button again right before pressing it. From [Joyride](https://github.com/fundotinc/joyride): how to draw a pointer over other apps and send gestures on a normal, unrooted phone. The code here is my own.

MIT licence, see [LICENSE](LICENSE).

OpenAI and Skydive are trademarks of OpenAI. Claude and Claude Code are trademarks of Anthropic. Android, Chrome and Google Flights belong to Google, Samsung and Galaxy to Samsung. This project is not affiliated with or endorsed by any of them.
