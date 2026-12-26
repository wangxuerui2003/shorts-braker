# What was tested

Rules depend on the exact version of the other app, so this page says what was really tried and what was not.

## Built-in apps on a real phone

Phone: Redmi K60 Ultra, Android 13, MIUI 14, 1220 x 2712.
Touches were injected over adb on the physical phone, and the screen was compared before and after.

### Shorts Braker 2.0.0

These checks used debug builds of 2.0.0 while it was being finished.
The video was paused before most swipe runs, so that any change on the screen would show.

| App | Swipes that stayed on the same video | Also checked |
| --- | --- | --- |
| Bilibili 9.22.0 | 24 | pause, seek, comments, home page scrolling |
| WeChat 8.0.80 | 20 | pause, seek, comments opened and closed 4 times in a row |
| YouTube 21.15.291 | 24 | pause, seek, comments, home page scrolling |
| Instagram 425.0.0.47.61 | 36 | pause, seek, comments, a Reel opened from search, leaving Reels |
| Xiaohongshu 9.49.1 | 24 | pause, seek, comments, home page scrolling, photo notes and the photo viewer not covered |
| Facebook 557.0.0.59.72 | 24 | pause, seek, comments, home page scrolling |
| X 12.9.0-release.0 | 15 | pause, comments, home page scrolling |

The rules for Xiaohongshu, Facebook and X were made by teaching the apps on this phone, not by hand.
The signed 2.0.0 build was then checked again with 12 swipes each in Bilibili, WeChat, YouTube, Instagram and Xiaohongshu, plus pausing and leaving the video.
Facebook and X were not repeated with it, but the debug build they were tested with had the same app code.

### OneClip 1.0 to 1.2

OneClip is the earlier name of this app.

| App | Swipes in a row that stayed on the same video | Also checked |
| --- | --- | --- |
| Bilibili 9.22.0 | 30 | pause, seek, comments, home button, normal video page not covered |
| WeChat 8.0.80 | 30 | pause, seek, comments opened and closed 4 times in a row |
| YouTube 21.15.291 | 30 | pause, seek, comments, normal video, home page scrolling, opening a Short from the home page |
| Instagram 425.0.0.47.61 | 30 | pause, seek, comments, home feed scrolling, leaving Reels |

Each run mixed slow, fast, slanted, downward and edge swipes.
The [original notes](history/oneclip-releases.md) are in Chinese.

## Known gaps

- A swipe about 0.3 seconds after opening a Bilibili video got through, one at about 0.46 seconds was blocked.
- WeChat hides its page tree, so its seek bar position is an estimate made on this one phone.
- X has no seek bar that can be recognised, so dragging to seek is blocked there.
- In Instagram, one tap on the home tab out of 20 was dropped after the comments had been open.
  A second tap worked, and the cause is not known.
- In YouTube, the first of 11 taps did not leave the video paused.
  The other ten worked, and it is not known whether that tap was dropped or resumed a paused video.
- Xiaohongshu, Facebook and X are recognised by shape, which means reading more of the page.
  While scrolling the Xiaohongshu home page this took about 13% of one CPU core, and nothing when the page was still.
  Dropped frames did not increase.
- Not tested: ads, live streams, shared links, split screen, landscape, and running for days without a restart.
- YouTube and Instagram were tested as the official apps only, not as web pages, Lite versions or modified apps.

## Automated tests

- Unit tests cover rule parsing, rule learning, page matching and gesture decisions.
- End-to-end tests run on an emulator against the fake short-video app in [`demo/`](../demo).
  They teach that app from scratch, then check that swipes are blocked and that pause, seek, comments and normal pages still work.
- The last full run passed 9 of 9 on Android 14.
  On Android 16 it passed 8 of 9: one test swipe that should have changed the page did not, with no rule saved and nothing blocked by the app, and the same test passed when repeated.
  That check now swipes up to three times, and it passed on Android 16 before the emulator was closed.
