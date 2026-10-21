# Aura AI – complete UI/UX layer (Jetpack Compose)

Hand this folder to the coding agent. It replaces the app's **entire presentation layer**. Business logic
(voice engine, recogniser, hotword, commands, memory, tools, permissions plumbing) stays where it is and is
reached only through the models/callbacks in `model/` and `app/AuraApp.kt`.

**Status: written without access to the project and NOT compiled or run.** Expect small import/version fixes
on first build. No screenshots have been rendered or compared against the boards yet.

## Colours
Exactly the written palette: dark `#05091A / #0B1530 / #102344`, cyan `#00D9FF`, blue `#168CFF`, violet `#8557FF`,
magenta `#D94FFF`, text `#F5F8FF / #B7C5DE`; light `#F5F8FF / #FFFFFF / #EAF1FC`, text `#101A32 / #46546D`.
Tokens I derived (not in the written list, all in `theme/AuraTheme.kt`): muted text, borders/dividers, glass alphas,
status colours, and `accentText` (`#0A6FD6` in light – plain cyan is unreadable as text on white).

## Folder map
```
theme/AuraTheme.kt              tokens (dark/light/high-contrast), typography, AuraAppearance, AuraTheme { }
components/AuraGlyphs.kt        33 Canvas icons (no icon library)
components/AuraBrand.kt         AuraLogo, AuraAppIcon, AuraWordmark, AuraWaveform
components/AuraSurfaces.kt      AuraText, background, GlassSurface, edge glow, buttons, switch, radio, StatusPill, AuraScreen
components/AuraRows.kt          settings / toggle / permission / activation rows, segmented control
components/AuraControls.kt      slider, text field, choice dialog, overflow menu, radio/value rows, state message,
                                response card, labeled round button, overlay diagram
model/AuraUiModels.kt           overlay AuraState + actions, permissions, activation, control-centre state, AuraDestination
model/AuraSettingsModels.kt     voice, companion, accessibility, screen-reading, memory/automation/list, about models
screens/AuraOnboardingScreens   Splash, Welcome, Permission setup, Activation mode
screens/AuraControlCentreScreen Main app (settings home)
screens/AuraSettingsScreens     Voice & Activation, Companion, Appearance, Accessibility, Display over other apps, Privacy & Permissions
screens/AuraSupportScreens      About & Support, LLM Settings (planned), Screen Reading, generic list, Memory hub, Automations hub
screens/AuraOverlayScreen       The summoned full-screen Aura
app/AuraApp.kt                  AuraApp(model, actions): theme + splash + onboarding + back stack + every page
```
Package is `com.aura.ui.*` – find/replace to the real package.

## Spec screen → composable
| Spec | Composable |
|---|---|
| 1 Splash / icon | `AuraSplashScreen`, `AuraAppIcon` |
| 2 Welcome | `AuraWelcomeScreen` |
| 3 Permission setup | `AuraPermissionSetupScreen` |
| 4 Activation selection | `AuraActivationModeScreen` |
| 5 + 7 Main app / settings overview | `AuraControlCentreScreen` |
| 6 Summoned overlay (12 states) | `AuraOverlayScreen` + `AuraState` |
| 8 Voice & Activation | `AuraVoiceActivationScreen` |
| 9 Companion Mode | `AuraCompanionScreen` |
| 10 Appearance | `AuraAppearanceScreen` |
| 11 Accessibility | `AuraAccessibilityScreen` |
| 12 Display over other apps | `AuraOverlayPermissionScreen` |
| 13 Screen reading | `AuraScreenReadingScreen` |
| 14 Memory & Context | `AuraMemoryScreen` + `AuraListScreen` (history / saved / personal / privacy) |
| 15 Automations | `AuraAutomationsScreen` + `AuraListScreen` (triggers / routines / integrations / history) |
| 16 About & Support | `AuraAboutScreen` |
| 17 LLM settings (planned) | `AuraLlmSettingsScreen` – all controls disabled, no network, no keys |
| 18 Professional responses | `AuraResponseCard` (info / confirm / success / warning / error); text always comes from the pipeline |
| Privacy & Permissions hub | `AuraPrivacyPermissionsScreen` |

## Replacing the old UI (checklist)
1. Add the folder; assumptions: Compose UI/foundation ≥ 1.2, `androidx.activity:activity-compose` (BackHandler),
   edge-to-edge enabled in the Activity. No Material/Material3/icons artifact is used.
2. In the Activity: `setContent { AuraApp(model = …, actions = …) }`. Build `AuraAppModel` from real state
   (`collectAsState`), `null` while loading. Delete the old Activity screens, theme and orb/Tap-to-Talk home UI.
3. Overlay host: `AuraOverlayScreen(state = AuraState…, actions = AuraOverlayActions(…))` inside `AuraTheme(appearance)`.
   Clear `FLAG_NOT_FOCUSABLE` while typing; `softInputMode = ADJUST_RESIZE`.
4. Wire EVERY callback in `AuraAppActions` / `AuraOverlayActions`. Defaults are no-ops, so an unwired one does nothing:
   permissions (re-read real state on ON_RESUME), activation, voice, companion, accessibility, appearance
   (persist `AuraAppearance`), list actions per destination, about links, `onScreenShown` (load page data).
5. Never fabricate: mic levels (`Listening.levels` real or null), permission/service states, screen-reading text,
   response text, counts. Hide rows/links that don't exist (null callbacks / flags do this).
6. Product copy to verify against real behaviour: "Listens for the wake phrase using the microphone", "Needs Display
   over other apps", "Needs the Accessibility Service", "Privacy first / You choose what Aura can access".

## Known gaps / risks
- Boards' bottom nav (Home/Settings/More) is not built (spec says preserve existing navigation).
- No background blur in the overlay (needs API 31+ window blur on the host window).
- Font is system sans-serif; swap `AuraTypography.family` for the brand font.
- In-app logo: uses the Gemini-generated image in `drawable-nodpi/aura_generated_logo.jpg`, center-cropped with a 2.1× zoom to remove the rounded tile border. Check small-size rendering on a real device.
- Tablet / landscape / foldable layouts are untested (content is scrollable; overlay panel max width 480dp).
- Text-field pages rely on `imePadding()`; verify on device with the keyboard open.
