# Orrery iOS sample app

A minimal Compose Multiplatform host app for iOS (#185). It shows the same year ↔ month
**Zoom** screen as the Android sample's Zoom tab (#142): the Kotlin code is shared, in
[`:sample-shared`](../sample-shared/src/commonMain/kotlin/me/kozakov/orrery/sample/YearZoomScreen.kt),
and [`MainViewController.kt`](../sample-shared/src/iosMain/kotlin/me/kozakov/orrery/sample/MainViewController.kt)
wraps it in a `UIViewController` for SwiftUI. It exists mainly for on-device and VoiceOver checks;
it is not published.

## Requirements

- macOS on Apple silicon, Xcode 16 or later (the project uses Xcode 16 folder references).
- JDK 17 installed, for example under `/Library/Java/JavaVirtualMachines`. Xcode runs Gradle
  from a build phase and finds the JDK through `/usr/bin/java` (or `JAVA_HOME`).
- The simulator build is arm64 only: Orrery ships no `iosX64` (Intel simulator) target.

## Run it in Xcode

1. Open `iosApp/iosApp.xcodeproj` in Xcode.
2. Pick the **iosApp** scheme and an iPhone simulator (or a connected device, see below).
3. Press **Run** (⌘R). The first build takes a few minutes: the *Compile Kotlin Framework*
   build phase runs `./gradlew :sample-shared:embedAndSignAppleFrameworkForXcode` from the
   repository root, which links the `SampleShared` framework for the selected SDK and
   configuration.

On a device, select your team under the iosApp target › **Signing & Capabilities** first (a
free personal team is enough) and change the bundle identifier if Xcode reports it as taken.

From the command line (what CI runs, without code signing):

```sh
xcodebuild -project iosApp/iosApp.xcodeproj -target iosApp -configuration Debug \
  -sdk iphonesimulator ARCHS=arm64 ONLY_ACTIVE_ARCH=NO CODE_SIGNING_ALLOWED=NO build
```

To build only the Kotlin framework: `./gradlew :sample-shared:linkDebugFrameworkIosSimulatorArm64`.

## VoiceOver check of the zoom

The iOS Simulator has no VoiceOver, so use a device (Xcode's Accessibility Inspector on the
simulator shows the element tree and labels, but not the spoken order or announcements).

1. Run the app on the device as above.
2. Turn on VoiceOver: Settings › Accessibility › VoiceOver (or set the Accessibility Shortcut
   to VoiceOver and triple-click the side button), then switch back to the app.
3. **Year level.** Swipe right from the top: the previous-year button, the year, the next-year
   button, then the twelve mini-months in order. Each mini-month should be a single element
   that can be activated (a button), not one element per day.
4. **Open.** Double-tap a mini-month, for example the current month. Expected: the month zooms
   in, VoiceOver announces the open month (`Showing <Month> <year>`, the pane title), and
   swiping now only reaches the month layer: the **Year** button, the month header with its
   arrows, then the days. No mini-month of the overview is reachable.
5. **Page.** Use the header's next-month arrow, then swipe through a few days to check their
   labels and states (today, holidays).
6. **Close.** Double-tap **Year**. Expected: the month zooms back into its cell, VoiceOver
   announces `Showing year <year>`, and only the year overview is reachable again; the month
   layer's elements are gone.
7. **Reduced motion.** Turn on Settings › Accessibility › Motion › Reduce Motion and repeat 4–6.
   The layers should swap at once, with the same announcements and the same reachable elements.
8. Optionally repeat 3–6 with a larger text size (Settings › Accessibility › Display & Text
   Size › Larger Text) and in another language the library ships (de, es, ja, uk, zh-Hans)
   to hear the localized announcements.

Note what differs from the expectations above, with the iOS version and device, in the issue.
