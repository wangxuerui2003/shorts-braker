# Notes for coding agents

- Build and test: `./gradlew check assembleDebug`, and `python3 -m unittest discover -s scripts` for the scripts.
- End-to-end tests: `./gradlew :demo:connectedDebugAndroidTest`.
  Set `ANDROID_SERIAL` to an emulator first, because phones attached to the same machine would be changed too.
- App-specific knowledge goes into `app/src/main/assets/rules/*.json`, never into Java.
  The format is in [docs/rules.md](docs/rules.md).
- Hard limits: no internet permission, no runtime dependencies, never read node text or content descriptions.
- User-visible text needs both `values/strings.xml` (English) and `values-zh/strings.xml` (Chinese).
- Code layout and release steps are in [CONTRIBUTING.md](CONTRIBUTING.md).
