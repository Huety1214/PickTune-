# PickTune 拾音

參考 Spotify、YouTube Music 功能的 Android 音樂 App(Kotlin)。
歌曲來自 iTunes Search API,每首提供約 30 秒試聽。

## 執行

1. 用 Android Studio 開啟這個資料夾,等 Gradle Sync 完成(第一次需要網路下載套件)。
2. 選擇 Android 8.0(API 26)以上的模擬器或手機,按 Run。

如果 Sync 顯示 Java 版本不相容,到 Settings > Build Tools > Gradle,把 Gradle JDK 改成 17 或 21。

## 功能

| 功能 | 主要檔案 |
|---|---|
| 首頁:情境推薦、最近播放 | `HomeFragment` |
| 搜尋歌曲 | `SearchFragment`、`ITunesApi` |
| 背景播放、通知列控制、睡眠定時 | `PlaybackService` |
| 播放畫面:進度、隨機、循環、收藏 | `PlayerActivity` |
| 迷你播放器 | `MainActivity` |
| 收藏、播放清單 | `LibraryFragment`、`TrackListActivity`、`MusicDatabase` |
| 聽歌猜歌名 | `QuizFragment` |

## 使用技術

| 類別 | 技術 | 位置 |
|---|---|---|
| 外部 API | iTunes Search API(OkHttp + Gson) | `api/ITunesApi.kt` |
| 課堂 | Activity / Intent | `ui/*Activity.kt` |
| 課堂 | ListView + BaseAdapter | `ui/TrackAdapter.kt` |
| 課堂 | Service | `player/PlaybackService.kt` |
| 課堂 | Toast、SQLite | `ui/Extensions.kt`、`data/MusicDatabase.kt` |
| 課外 | ExoPlayer(Media3) | `player/PlaybackService.kt`、`ui/QuizFragment.kt` |
| 課外 | Lottie | `res/raw/equalizer.json`、`ui/PlayerActivity.kt` |

## 架構

```
畫面 (Activity / Fragment)
  ├─ 搜尋、推薦 ─→ ITunesApi ─→ iTunes Search API
  ├─ 播放控制 ──→ MediaController ─→ PlaybackService(ExoPlayer)
  └─ 收藏、清單 ─→ MusicDatabase(SQLite) ←─ PlaybackService 寫入最近播放
```
