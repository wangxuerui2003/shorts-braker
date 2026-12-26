# Contributing

Issues and pull requests are welcome in English or Chinese.
欢迎用中文提 issue 和 PR。

## Add an app

You do not need to write code.

1. On the phone, use **Teach a new app** until swiping is blocked and everything else still works.
2. Check the things people do all the time: pause, seek, open and close comments, go back, scroll the home page, open a normal video.
3. Tap the app in the list and choose **Export**.
4. Either attach the file to a [new app issue](../../issues/new?template=new-app.yml), or open a pull request yourself:

```sh
python3 scripts/add-rule.py ~/Downloads/com.example.video.json
./gradlew :app:testDebugUnitTest
```

The script puts the rule in `app/src/main/assets/rules` and the recorded pages in `app/src/test/resources/pages`.
From then on, every build checks that the rule matches the recorded videos and nothing else.

Before you open the pull request, edit the rule file so that `name` and `scope` have good `en` text, and other languages if you know them.
[docs/rules.md](docs/rules.md) explains every field.

If the app cannot be taught, export what was recorded and open an issue with it.

## Fix a broken rule

An app update may rename controls.
Teach the app again, choose **Replace**, and export the new rule.
If the old version is still common, keep the old player in the file and add the new one next to it.

## Work on the code

You need JDK 21 and Android SDK 36.
The app is plain Java 17 and has no runtime dependencies.
Please keep it that way, since people have to trust it with a powerful permission.

```sh
./gradlew check assembleDebug              # unit tests, lint, APK
./gradlew :demo:connectedDebugAndroidTest  # end-to-end tests, needs an emulator
```

The end-to-end tests turn accessibility services on and off and install two apps.
Run them on an emulator with Android 13 or later, not on your own phone.

| Part | Where |
| --- | --- |
| Rule model and matching | `AppRule`, `Player`, `Rulebook`, `RuleJson`, `RuleStore` |
| Learning a rule from recorded pages | `Page`, `Evidence`, `RuleLearner`, `RuleMerge`, `Lesson` |
| Recognising pages by shape when IDs are useless | `Structure` |
| Telling a tap, a seek and a swipe apart | `TouchTrace`, `DragRule` |
| Android service and overlays | `BrakeService`, `Shield`, `LessonRunner`, `LessonCard`, `PlayerReader` |
| Screens | `MainActivity`, `AppPickerActivity` |
| Fake short-video app for tests | `demo/` |
| Page trees captured from real apps | `app/src/test/resources/trees` |

Some ground rules:

- App-specific knowledge belongs in rule files.
  Do not branch on a package name in Java.
- When in doubt, do not cover the page.
  Missing a swipe is annoying, blocking a chat or a payment screen is worse.
- Never read node text or content descriptions, and never add the internet permission.
- A bug in gesture or page handling needs a test that fails without the fix.

## Release

For maintainers.

1. Update `versionCode` and `versionName` in `app/build.gradle`, and [CHANGELOG.md](CHANGELOG.md).
2. Push a tag such as `v2.0.0`.
   The release workflow builds, signs and uploads the APK with its SHA-256.

The workflow needs two repository secrets: `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD`.
`scripts/package.sh` makes the same signed APK locally.
On its first run it creates a key in `~/.android/shorts-braker`.
Back that folder up, because Android refuses updates signed with a different key.
