## What and why

## How it was checked

- [ ] `./gradlew check` passes
- [ ] For a new or changed rule: app version, phone and Android version are listed, and pause, seek, comments, back and normal pages still work
- [ ] For a change to gestures, overlays or lessons: `./gradlew :demo:connectedDebugAndroidTest` passes on an emulator
