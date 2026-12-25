# What was tested

Rules depend on the exact version of the other app, so this page says what was really tried and what was not.

## Built-in apps on a real phone

Phone: Redmi K60 Ultra, Android 13, MIUI 14, 1220 x 2712.
Touches were injected over adb on the physical phone, and the screen was compared before and after.
These checks were done with OneClip 1.0 to 1.2, the earlier name of this app, using the same rules.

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
- Not tested: ads, live streams, shared links, split screen, landscape, and running for days without a restart.
- YouTube and Instagram were tested as the official apps only, not as web pages, Lite versions or modified apps.

## Automated tests

- Unit tests cover rule parsing, rule learning, page matching and gesture decisions.
- End-to-end tests run on an emulator against the fake short-video app in [`demo/`](../demo).
  They teach that app from scratch, then check that swipes are blocked and that pause, seek, comments and normal pages still work.
