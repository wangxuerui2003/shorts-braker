# Rule files

Everything Shorts Braker knows about an app lives in one JSON file.
The built-in ones are in [`app/src/main/assets/rules`](../app/src/main/assets/rules), one file per app, named after the Android package.
Rules made by teaching or importing use the same format.
A rule on the phone replaces the built-in rule for the same app until it is deleted.

Most rules should come from [teaching the app](../CONTRIBUTING.md#add-an-app).
Read on if you want to tune one, or if an app cannot be taught.

## Example

All names here are made up.

```json
{
  "schema": 1,
  "package": "com.example.video",
  "name": { "en": "Example Video", "zh": "示例视频" },
  "scope": { "en": "Vertical feed", "zh": "竖屏推荐" },
  "testedVersions": ["3.1.0"],
  "players": [
    {
      "pager": "feed_pager",
      "required": ["video_container", "player_controls"],
      "excluded": ["comment_panel"],
      "progress": "playback_bar",
      "skipButtons": ["next_video"]
    }
  ]
}
```

## App fields

| Field | Needed | Meaning |
| --- | --- | --- |
| `schema` | yes | Format version, always `1`. |
| `package` | yes | Android package name. Must equal the file name without `.json`. |
| `name` | yes | App name by language code. `en` is required and is the fallback. |
| `scope` | no | Which part of the app is covered, by language code. |
| `testedVersions` | no | App versions this rule was checked on. |
| `players` | yes | One entry per kind of video page, 1 to 16. The first match wins. |

Use more than one player when an app has several video pages, or when two versions of the app use different control names.

## Player fields

An ID is the part after `:id/` in an Android view ID.
Write the full form, such as `com.other.library:id/pager`, if the control belongs to another package.

| Field | Needed | Meaning |
| --- | --- | --- |
| `pager` | yes | The control that swipes between videos. It must fill a portrait screen. |
| `required` | yes | Other controls that must be visible at the same time. At least one. |
| `excluded` | no | Controls that must not be visible, such as an open comment panel. |
| `progress` | no | The seek bar, or the control that directly contains it. Sideways drags on it are passed on. |
| `skipButtons` | no | Next and previous buttons. Taps on them are swallowed. |
| `clickTargets` | no | Controls to click directly instead of replaying the tap as a gesture. Use it when a replayed tap is unreliable. |
| `activities` | no | Only match on these activity class names. |
| `openingActivity` | no | A screen that is only ever a video player. Protection starts up to 750 ms early while its page is still sliding in. |
| `eventFeed` | no | For apps that hide their page tree. See below. |

Taps, pauses and seek drags always go through if none of the optional fields are set, except that seeking needs `progress`.

## Why one ID is not enough

Apps keep old pages around.
Instagram keeps an invisible Reels pager on its home page, and YouTube leaves the Shorts time bar behind after you leave Shorts.
That is why a rule needs the pager to fill the screen **and** other controls to be visible with it.

Good `required` controls are large containers that every video has, such as the player surface.
Avoid captions, badges, or anything that only some videos show.
Never identify a page by its text, by video length or by how often someone swipes.

## Apps that hide their page tree

Some apps give accessibility services an empty window but still send scroll events that carry the control.
WeChat Channels is one.
Such a player uses `eventFeed`:

```json
{
  "activities": ["com.example.video.FeedActivity"],
  "pager": "feed",
  "required": ["video_item"],
  "eventFeed": {
    "panelClass": "androidx.recyclerview.widget.RecyclerView",
    "seekPosition": 0.905
  }
}
```

- `activities` is required, because the activity is the only proof of which page is open.
- `required` holds exactly one ID, a direct child of the pager.
- `panelClass` is the class of the comment list, used to notice that comments are open.
- `seekPosition` is where the seek bar sits, from 0 (top of the pager) to 1 (bottom).
  Use `0` to turn seeking off.
- `excluded`, `progress` and `openingActivity` cannot be combined with it.

The seek position is an estimate and can be off on other screens.

## Recorded pages

A lesson also records the pages it saw.
In an exported file they sit next to the rule:

```json
{
  "schema": 1,
  "rule": { },
  "evidence": {
    "package": "com.example.video",
    "version": "3.1.0",
    "scrolled": ["feed_pager"],
    "pages": [
      {
        "kind": "video",
        "width": 1080,
        "height": 2400,
        "nodes": [
          { "id": "feed_pager", "class": "androidx.viewpager2.widget.ViewPager2", "box": [0, 0, 1080, 2256], "scroll": true }
        ]
      }
    ]
  }
}
```

`kind` is `video`, `comments` or `other`.
A rule must match every `video` page and none of the others.
When the evidence is checked in under `app/src/test/resources/pages`, the tests enforce exactly that on every build.
