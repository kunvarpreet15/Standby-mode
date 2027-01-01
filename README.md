# StandBy Mode

Turn an Android phone on a charging stand into a bedside clock, a desk display, or a photo frame. Keep the time on one side while you check your next meeting, change tracks, or scroll through the forecast on the other.

![Illustration of the Bold Digital, Analog, and Retro Flip clock faces at 10:10](docs/clock-faces.svg)

**Android 13+** · **Kotlin** · **Jetpack Compose** · **Material 3**

[Getting started](#getting-started) · [Charging setup](#charging-setup) · [Optional access](#optional-access) · [Build from source](#build-from-source)

## Getting started

Open **StandBy Mode** and follow the setup screens. You can skip all optional permissions and start with the clock. Swipe left or right between three views.

| View | What to try |
| --- | --- |
| **Duo Layout** | Swipe up or down in either pane to switch widgets independently. Press and hold a pane to edit its stack. Choose from Clock, Battery, Media, Calendar, Schedule, Weather, Photo Frame and optional experimental widgets. |
| **Fullscreen Clock** | Tap the gear in the top-right corner to choose Bold Digital, Analog, or Retro Flip. Pick an accent color and switch between 12-hour and 24-hour time. |
| **Photo Frame** | Select photos with Android’s photo picker for a full-screen slideshow. You can also add Photo Frame to a Duo pane. |

**Try Quad (2 × 2) or Six (3 × 2)** by pressing and holding a pane on the first page. Choose **Dashboard layout**, select **Quad** or **Six**, then tap **Apply**. On first use, each grid copies Duo’s two selected built-in widgets into the first two cells and leaves the rest empty. Canceling the preview leaves your layout unchanged. Tap an empty cell to add a widget. Swipe vertically within a cell to change its stack. The gear moves to the lower right in both grids.

Duo, Quad and Six keep independent stacks, selections and styles. Choose **Dashboard layout → Duo → Apply** to return. Widget visibility switches in Settings target Duo. Use each grid cell’s editor to change its contents. Small cells show compact versions of some widgets, and only the first visible photo cell advances automatically. If the window or text size leaves too little room, the app displays Duo temporarily and restores your chosen grid when it fits again.

**Hide or restore widgets** in Settings. Switching off Media, Calendar, Weather or Photo Frame keeps each Duo copy, its position and its style. Switching it back on restores the original selection unless you chose a different widget in the meantime. First-time setup adds a copy to each Duo pane. Quad and Six are independent. Hiding Photo Frame also pauses the fullscreen slideshow and keeps the selected photos.

**Media in Duo** and **Media on fullscreen clock** have separate switches. The fullscreen switch inherits your previous media setting on upgrade. Denying or revoking access leaves saved widgets in place. Use the access prompt in the widget to restore access. Android notification access alone never starts notification counting.

**Undo an edit** by tapping **Undo** after **Remove** or **Replace** while the pane editor is still open. This restores the last change if that pane has not been edited again. Closing the editor ends the undo opportunity.

**Customize a Duo clock** by pressing and holding its pane, selecting a clock and tapping **Clock style**. Bold Digital offers Minimal, Large and Modern. Analog offers Classic, Bauhaus and Chronograph. Tap **Apply** to save a design or **Original** and then **Apply** to restore the standard face. Each clock remembers its digital and analog choices separately. Retro Flip, the fullscreen clock and the screen saver keep their existing designs.

**Customize a battery widget** by pressing and holding its Duo pane. Select the Battery widget in the pane editor, then tap **Battery style**. Preview Original, Ring, Bar, or Minimal and tap **Apply**. Each copy remembers its own style. Choose Original to restore the standard card.

**Customize Media or Calendar** by pressing and holding a Duo pane. Select the widget, tap **Media style** or **Calendar style** and choose **Apply** after previewing. Each widget remembers its own choice. Select **Original** to restore the standard view.

- Media offers Compact, Album Art and Minimal. Seeking is available when the player supports it. Night Mode displays album covers in dim red.
- Calendar offers Classic, Minimal and Agenda. Tap a date in Classic or Minimal to open its events. In Agenda, tap a date to update the list, then tap the list or the selected date to see all events.
- **Schedule** is optional. Press and hold a Duo pane, choose **Add widget → Schedule**, then open **Schedule style** to choose Large Event, Compact Agenda or Timeline. It shares calendar access with Calendar and works even when Calendar is hidden. Older app versions show the layout saved before the first newer widget was added.
- **System Dashboard** is experimental. Press and hold a Duo pane, then choose **Add widget → Show experimental widgets → System Dashboard**. Use **System Dashboard style** to preview Minimal, Rings or Grid. Small panes fall back to Minimal without changing the saved style. RAM and internal storage show the percentage used, and battery shows the charge remaining. Both panes share updates while visible.

**Notification count** is experimental and off by default. Press and hold a pane in Duo, Quad or Six, then choose **Add widget → Show experimental widgets → Notification count**. Tap **Show count**. If Android needs notification access, grant it in Settings, return to the widget and tap **Show count** again. Choose **Show until hidden** to start counting. Media access alone never starts counting.

The widget shows a total for active alerts, excluding StandBy Mode’s own notifications, media transport controls, ongoing notifications and group summaries. It checks the posting app, category and flags. It never reads message text or stores, logs or sends notification records. Tap **Hide** to stop. Leaving the widget, losing focus, locking the device or losing listener access ends the session. Only widget placement is saved. The screen saver never shows the count.

**Saved layouts after an upgrade** — Your current Duo layout stays in its original format. When you first use Quad, Six, Schedule, System Dashboard or Notification count, the app keeps a separate copy for older versions. If an older version changes that copy, choose which layout to use or select **Decide later** to pause layout editing. Both copies remain available under **Settings → Switch saved layout**. Other app preferences stay shared.

For a nightstand, try **Night Mode** for a red display against black. **Scheduled dimming** lowers brightness during the hours you choose. Tap the dimmed display to brighten it for 15 seconds.

## Charging setup

**To start the clock automatically when the screen times out**

1. Tap **Open screen saver settings** during setup, or search for **Screen saver** in Android Settings.
2. Select **StandBy Mode** and choose **While charging**.
3. Plug in the phone and let the screen time out. Android starts the screen saver with your selected clock face.

**To keep using the interactive display**, open the app and enable **Auto-activate in landscape while charging**. Turn the phone sideways on its charger to enter full screen. Enable **Keep Screen Awake while charging** if you want the app to stay visible until you unplug.

> If the screen saver never starts, check whether **Keep Screen Awake while charging** is holding the app open. Android needs the screen to time out before it can start the screen saver.

## Optional access

| Feature | What it uses |
| --- | --- |
| Calendar and Schedule | Calendar read access for the month view and upcoming events. |
| System Dashboard | Android grants `ACCESS_NETWORK_STATE` at install time to show the default connection type. No network names or identifiers are collected. Internal storage totals require no file access permission. |
| Weather | Approximate location coordinates sent to [Open-Meteo](https://open-meteo.com/) to fetch the local forecast. |
| Notification count | Uses the same Android listener as Media, with separate confirmation for each visible session. |
| Media | Android notification access to find active media sessions and show playback controls. |
| Photo Frame | Access to the individual photos you select in the system picker. |
| Charging shortcut | Permission to post a notification when power connects. |
| Lock on entry | Device administrator access for the **Force Lock** action when you tap the charging notification. |

## Build from source

Install JDK 25 for the Gradle daemon and Android SDK Platform **37.2**. The app targets API 37 and supports devices running API 33 or later. The repository includes the Gradle wrapper.

```bash
git clone https://github.com/kunvarpreet15/Standby-mode.git
cd Standby-mode
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat` in place of `./gradlew`. If Gradle cannot locate the SDK, set `ANDROID_HOME` or add `sdk.dir` to `local.properties`.

The build produces two APKs in `app/build/outputs/apk/debug/`. Choose the file that matches your device.

| Device architecture | Debug APK |
| --- | --- |
| 64-bit ARM | `app-arm64-v8a-debug.apk` |
| 32-bit ARM | `app-armeabi-v7a-debug.apk` |

The [build configuration](app/build.gradle.kts) excludes x86, x86_64, and universal APKs. For emulator testing, use an ARM system image.

### Development commands

```bash
./gradlew :app:installDebug       # Install on a connected device
./gradlew :app:testDebugUnitTest  # Run local JVM tests
./gradlew :app:lintDebug          # Run Android lint
```

### Code guide

- [ActivePanes.kt](app/src/main/java/com/kunvarpreet/standbymode/core/configuration/ActivePanes.kt) resolves the visible stacks in display order. The app supports Duo, Quad and Six. Widget switches in Settings affect only Duo.
- [MainActivity.kt](app/src/main/java/com/kunvarpreet/standbymode/MainActivity.kt) connects onboarding, settings, and the three swipeable views.
- [UI](app/src/main/java/com/kunvarpreet/standbymode/ui) contains the Compose clock faces, widget panes, photo frame, and screen saver display.
- [Core](app/src/main/java/com/kunvarpreet/standbymode/core) handles timekeeping, display profiles, DataStore preferences, and Android services.
- [Unit tests](app/src/test/java/com/kunvarpreet/standbymode/core) cover clock calculations, charging behavior, night schedules, widget configuration, photo cropping, and more.
