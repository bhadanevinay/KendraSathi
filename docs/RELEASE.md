# Android release build

`assembleRelease` was run successfully, including R8 optimization. The generated `app-release-unsigned.apk` is a build artifact, not an installable signed distribution. The debug APK is signed with the local Android debug certificate.

1. Complete Firebase/Render setup and verify the full live workflow with separate owner, teacher and principal accounts. Add the release signing certificate SHA-1/SHA-256 to Firebase before testing release Google sign-in.
2. In Android Studio open `android/`, select Build → Generate Signed App Bundle or APK → APK, create or select your private release keystore outside the repository, choose `release`, and build. Do not share keystore passwords or store them in Gradle source. The configured release build enables R8 shrinking.
3. For a locally assembled unsigned release use `./gradlew assembleRelease`; installable distribution still requires your release signing configuration. For Play distribution, use the signed Android App Bundle workflow and review the current Play target API, data-safety and educational privacy requirements before submission.
4. This project's stable pinned build stack is AGP 8.7.3 / Gradle 8.9 / Kotlin and Compose compiler 2.0.21, compile/target SDK 35, min SDK 23. Dependencies were resolved and compiled together. Updating target SDK or libraries requires the normal compatibility and device tests; see the current [Android AGP compatibility reference](https://developer.android.com/build/releases/agp-8-7-0-release-notes).
5. Verify Marathi shaping and font scaling, the horizontal question/answer layout at 320/360/393dp and tablets, Android 6+ behavior, notification permission denial, cold starts, sign-out cleanup, and a timeout/retry after a committed submission. Bundle language splitting is disabled so Marathi/English remain available offline.

Bundled Noto Sans Devanagari uses the SIL Open Font License; the full license is in `docs/licenses/`. The launcher is an original vector adaptive icon and does not require downloaded imagery.
