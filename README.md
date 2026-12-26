# Shorts Braker

[简体中文](README.zh-CN.md)

Watch the one short video you opened.
The swipe to the next one does nothing.

Shorts Braker is a small Android app that puts a brake on endless vertical video feeds.
You can still play, pause, seek, read comments and go back.
Only the swipe that would bring the next video is blocked.
There is no account, no network permission, no timer and no "five more minutes" button.

It works with seven apps out of the box, and you can teach it a new app on the phone in about four taps, without writing code.

<p>
  <img src="docs/images/blocked-en.png" width="230" alt="A swipe was blocked on a video page">
  <img src="docs/images/lesson-en.png" width="230" alt="The lesson card on top of a video">
  <img src="docs/images/home-en.png" width="230" alt="The main screen with the list of apps">
</p>

## Supported apps

| App | Page it covers | Tested version |
| --- | --- | --- |
| Bilibili | Vertical Story feed | 9.22.0 |
| WeChat Channels | Feed opened from Discover | 8.0.80 |
| YouTube | Shorts | 21.15.291 |
| Instagram | Reels | 425.0.0.47.61 |
| Xiaohongshu (RedNote) | Video notes | 9.49.1 |
| Facebook | Reels | 557.0.0.59.72 |
| X | Video feed, without seeking by drag | 12.9.0-release.0 |

Other versions often work too, but an app update can rename its controls and break a rule.
When that happens, teach the app again.
See [what was tested and how](docs/verification.md).

## Install

You need Android 13 or later.

1. Download the APK from the [latest release](../../releases/latest) and install it.
2. Open Shorts Braker and tap **Open accessibility settings**.
3. Turn on the service called **Shorts Braker**.

If Android says the setting is restricted, open the system page **Apps > Shorts Braker**, tap the menu in the top corner and choose **Allow restricted settings**.
Android shows this for apps that were not installed from a store.

To stop using it, turn the service off in the same place or uninstall the app.

## Teach it a new app

Tap **Teach a new app**, pick the app, and follow the card that floats on top of it:

1. Open a video and tap **This is it**.
2. Swipe to the next video, pause it, and tap again.
3. Open the comments and tap again, or skip this step if there are none.
4. Leave the video, open a normal page such as home or messages, and tap again.

Shorts Braker compares these pages, works out what is unique to the video page and writes a rule.
It then checks the rule against every page you showed it.
The rule is only saved if it matches the videos and nothing else, and it starts working right away.

You can export the rule as a file, send it to a friend who can import it, or [contribute it](CONTRIBUTING.md#add-an-app) so everyone gets it in the next version.

This works even if an app hides the names of its controls, as Xiaohongshu, Facebook and X do.
Some apps hide their whole page structure from accessibility services, or draw everything on one canvas.
Those cannot be taught this way.
Shorts Braker tells you so and lets you export what it saw, which is a good start for a [hand-written rule](docs/rules.md).

## What it does not do

- It blocks the swipe, not autoplay.
  If the app moves on by itself when a video ends, turn that option off in the app.
- It does not stop you from going back and opening another video.
- It covers Android apps, not the same sites in a browser.
- A swipe made in the first fraction of a second, before Android reports that the page has opened, can get through.
- It covers portrait video only.

## Permissions and privacy

Android has no small permission for this job, so the app needs an accessibility service.
That is a powerful permission and you should know what it is used for:

- **Reading page structure**: control IDs, control types, sizes and positions, to recognise a video page.
  The code never asks for the text or descriptions of a control.
- **Sending gestures**: to pass your own taps and seek drags on to the video under the transparent layer.

The app has no internet permission, so it cannot send anything anywhere.
It takes no screenshots and keeps no history.
The only files it writes are the rules you teach or import, and the page structure recorded during a lesson.
Exported files contain control IDs, sizes, the app version and nothing you typed or watched.

## Build

Use JDK 21 and Android SDK 36.

```sh
./gradlew check assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.
[CONTRIBUTING.md](CONTRIBUTING.md) covers the code layout, the emulator tests and signed builds.

## License

[GPL-3.0](LICENSE).
If you publish a modified version, you must publish its source under the same license.

Shorts Braker is an independent project and is not affiliated with any of the apps it supports.
