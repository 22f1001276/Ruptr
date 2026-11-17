# RUPTR

RUPTR is a calm, local-first Android companion for turning an urge into a healthier next action. It combines thoughtful protection tools with a two-minute reset, practical focus controls, and progress that feels encouraging rather than punitive.

## A better pause, right when it matters

RUPTR is designed around one idea:

> You are in control. Every healthy choice moves you forward.

When a protected browser search or website is detected, RUPTR opens a focused interruption flow instead of a cold generic block screen. Choose a physical reset or breathing exercise, complete the two-minute timer, then check in with how the urge feels. If it is still strong, RUPTR offers a different next step such as a longer reset, a walk, journaling, a personal reminder, or reaching out to a trusted person.

## Highlights

| Feature | What it brings |
| --- | --- |
| **Local DNS Shield** | A user-approved local VPN filters standard IPv4 and IPv6 DNS against a large adult-domain blocklist while normal traffic stays on the device's existing network. |
| **Browser intention detection** | RUPTR checks selected browser address fields for protected domains, personal rules, keywords, and high-confidence local query signals. |
| **Private by design** | Browser text is processed on device. RUPTR does not store page content or send browser text to a backend. Screenshots are taken only if you turn on the optional Screen Guard, which scores each one in memory on the device and discards it. |
| **Panic Reset widget** | Add a compact home-screen Panic button for a deliberate reset before an urge becomes a search. |
| **Block Mode** | Create a focused stretch that keeps your chosen tools available while guiding everything else back to Home. RUPTR, Home, phone, and essential system tools remain reachable. |
| **Two-minute recovery** | Physical and breathing resets use a clear timer; physical resets can use the phone accelerometer with a manual rep fallback. |
| **Personal support** | Add an optional goal, self-written reminder, and trusted contact for a warmer second intervention. |
| **Growth, not guilt** | Clean-day check-ins, evening reflection, statistics, streak badges, and a growing plant visual make progress tangible. |
| **Thoughtful appearance** | Inter typography, system/light/dark themes, accessible states, and a calm navy, emerald, blue, amber, and red visual language. |

## How it works

```mermaid
flowchart LR
    A["Selected browser search or address"] --> B["On-device detection"]
    B --> C["RUPTR reset"]
    D["Standard IPv4 / IPv6 DNS"] --> E["Local DNS Shield"]
    E --> F["Local blocklist decision"]
    G["Panic Reset widget"] --> C
    H["Block Mode"] --> I["Chosen-app focus"]
```

The layers complement each other: DNS Shield quietly handles supported domain lookups, while browser detection creates a compassionate, visible intervention when it sees direct user intent in a selected browser.

## Collaboration with Codex and GPT-5.6

Building Ruptr was my first experience developing an Android application of this scale, and I collaborated with **Codex and GPT-5.6** throughout the entire development process. I used the codex and GPT-5.6 as the android developer working for me.

### How Codex Helped

Most of the project was built through an iterative workflow with Codex. I would describe a feature or problem, review the proposed implementation, test it on my device, and then refine it together until it behaved the way I wanted.

Codex helped me:

- Build Android features in Kotlin
- Implement the Local VPN service
- Work with the Accessibility Service
- Integrate DNS-based website blocking
- Debug crashes and Android lifecycle issues
- Refactor code into cleaner, reusable components
- Understand Android APIs and best practices

### Engineering Decisions

Codex not just used in writing code- it also shape the structure and features of the apps.
Some important engineering decisions included:

- Using **Local VPN + DNS filtering + Accessibility Service** together instead of relying on a single blocking method.
- Keeping website filtering on-device to improve privacy and reduce latency.
- Structuring the project into modular components to make future development easier.
- Improving the reliability of background protection using Android foreground services.


### Product & Design Decisions

GPT-5.6 and Codex also helped refine the overall user experience.

Together we explored ideas such as:

- Designing the Panic Button flow.
- Making blocked moments feel supportive instead of punitive.
- Organizing the dashboard around recovery instead of restrictions.
- Improving onboarding and permissions.
- Choosing wording that encourages users instead of making them feel judged.

### Debugging and Iteration

Like most software projects, Ruptr went through many steps debugging and refinement.

Codex helped troubleshoot issues involving:
- VPN service reliability
- Accessibility Service behavior
- Android background execution
- Permission handling
- Gradle configuration
- Kotlin errors
- Performance improvements

### How GPT-5.6 Contributed

While Codex focused primarily on implementation, GPT-5.6 helped with the broader aspects of the project.

It assisted with:

- Feature planning
- User experience ideas
- Project architecture discussions
- Documentation
- README writing
- Demo preparation
- Presentation planning

This allowed me to spend more time thinking about the problem I wanted to solve instead of getting stuck on implementation details.


## Built around your choices

### Protection that stays understandable

RUPTR's dashboard shows the live state of its protection coordinator, browser detector, DNS Shield, and Search Guard. Every indicator reflects Android's real current state, so it is easy to see what is ready.

### Rules that are easy to personalize

Settings lets people choose protected browsers, add personal websites and keyword cues, and select the apps available during Block Mode. Domains are normalized and subdomain-aware, so one rule can cover a full family of related hosts.

### A large, living local blocklist

RUPTR ships with a baseline of **165,538 adult-domain entries** and can refresh its local community-list cache. The baseline is built from trusted adult-domain sources including [HaGeZi](https://github.com/hagezi/dns-blocklists) and [StevenBlack](https://github.com/StevenBlack/hosts), with supplemental community feeds used to broaden coverage.

### Progress that feels human

- A personal goal can appear during an urge hit.
- The second intervention changes the activity instead of repeating the first one.
- Evening reflection offers calm, honest choices for peaceful days, urges overcome, or a reset after relapse.
- Growth badges evolve from a seed to a mature tree as a streak grows.
- Statistics distinguish peaceful days, urges overcome, and relapses.

## First-run experience

1. Add an optional goal.
2. Choose **Enable all protection**.
3. Approve Android notifications, local VPN access, and the browser detector in sequence.
4. Return to RUPTR to see each live protection layer verify itself.
5. Optionally enable Android Always-on VPN and battery optimization protection for extra resilience.

Permissions remain under the user's control in Android settings, and RUPTR keeps its setup language clear about what each permission enables.

## Privacy-first foundations

- Local Room and app-private preferences hold progress, personal rules, and optional support details.
- Android cloud backup and device-transfer backup are disabled for RUPTR data.
- The browser detector operates on short-lived address-field candidates in selected apps.
- RUPTR does not include an account system or browser-data analytics pipeline.
- Community lists are downloaded as public blocklist files; they never receive a user's individual browsing lookup history.

## Development setup

| Requirement | Version |
| --- | --- |
| Android SDK | Platform 36, Build Tools 36.0.0, Platform Tools |
| Android app | `minSdk 26`, `targetSdk 36` |
| JDK | 17 or a compatible newer JDK |
| Gradle | 8.13 |
| Android Gradle Plugin | 8.13.1 |

Create a local `local.properties` file with your Android SDK path:

```properties
sdk.dir=C\:\\Android\\Sdk
```

Build, verify, and install from the repository root:

```powershell
$env:JAVA_HOME = "C:\\Path\\To\\jdk-17"
$env:Path = "$env:JAVA_HOME\\bin;$env:Path"

gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r .\\app\\build\\outputs\\apk\\debug\\app-debug.apk
```

## Hackathon submission package

To keep the submission zip small, did not include generated or machine-local folders such as `app/build/`, `build/`, `.gradle/`, `.gradle-user-home/`, `.android-sdk/`, `.toolchains/`, `.kotlin/`, `.idea/`, `local.properties`, or build logs.

If a tester needs to recreate the generated files, use the source tree plus their own Android SDK installation, or run the helper scripts in `scripts/` to set up the SDK locally. Then create `local.properties` and rebuild from the repository root:

```powershell
$env:JAVA_HOME = "C:\\Path\\To\\jdk-17"
$env:Path = "$env:JAVA_HOME\\bin;$env:Path"

gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Those commands recreate the Gradle and app build outputs under the ignored folders above. If an APK is needed for device testing, install it after the build with `adb install -r .\\app\\build\\outputs\\apk\\debug\\app-debug.apk`.

## Device DNS validation

RUPTR includes a physical-device Wi-Fi to mobile-data to Wi-Fi matrix for validating the live DNS path. See [DNS Shield device tests](docs/DNS-SHIELD-DEVICE-TESTS.md) for the setup and commands.

## Project structure

| Path | Purpose |
| --- | --- |
| [`app/src/main/java/com/ruptr/app/data`](app/src/main/java/com/ruptr/app/data) | Local data, progress, preferences, blocklists, and refresh scheduling |
| [`app/src/main/java/com/ruptr/app/services`](app/src/main/java/com/ruptr/app/services) | DNS Shield, accessibility detection, matching, motion detection, and service coordination |
| [`app/src/main/java/com/ruptr/app/ui`](app/src/main/java/com/ruptr/app/ui) | Compose onboarding, dashboard, settings, recovery, and theme |
| [`app/src/main/java/com/ruptr/app/widgets`](app/src/main/java/com/ruptr/app/widgets) | Home-screen Panic Reset widget |
| [`app/src/test`](app/src/test) | Fast regression tests for matching, DNS, policies, motion, badges, and recovery flows |
| [`scripts`](scripts) | Android SDK, blocklist, and local-model helpers |

## The RUPTR feeling

Minimal wellness meets practical productivity: spacious layouts, gentle motion, high-clarity typography, and a calm visual system that feels supportive during a difficult moment. RUPTR is built to help someone pause, choose, and keep moving forward.
