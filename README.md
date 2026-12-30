# Sesame

Sesame is a photo browser. Swipe vertically through the feed, jump using the thumbnail strip or the waterfall gallery, and tap the heart to save a photo. The diagonal arrows switch between filling the screen and fitting the entire photo. Saves stay on the current device or browser.

| Client | Language | Main components |
| --- | --- | --- |
| iOS | Swift | SwiftUI, paged ScrollView, LazyVStack, AsyncImage |
| Android | Kotlin | Jetpack Compose, VerticalPager, LazyRow, LazyVerticalStaggeredGrid |
| H5 | TypeScript | Vue 3, Pinia, Vite, CSS scroll snap, CSS columns |
| Local API | TypeScript | Node HTTP server, JSON catalog, JPEG files |

## Start the local server

Use Node 22.13 or later. Run these commands from the repository root. The first command restores the locked dependencies and is only needed on a fresh checkout or after dependency changes.

```sh
npm ci
npm test
npm start
```

Open [Sesame](http://127.0.0.1:8787) and keep the server running. On desktop, use the wheel, arrow keys, Home or End. Use the grid button for the gallery and Escape to close it.

For development, run `npm run dev` in place of `npm start`. Vite reloads the Vue client as you edit it. Both modes serve the same photo API and use the same local address. Keep the same hostname and port to retain browser favorites. To change the port, set `PORT` and update both native base URLs.

## Web client

- `web/App.vue` renders the controls, gallery and status messages. `PhotoPage.vue` handles lazy loading and individual image retries. `PhotoChoices.vue` renders the shared gallery and filmstrip buttons.
- `web/library.ts` is the Pinia store for the catalog, current selection, fit mode and saved IDs. It reads and writes the existing `sesame.saved` key in localStorage.
- `web/usePhotoNavigation.ts` coordinates scroll snapping, keyboard shortcuts, resizing and gallery selection. The layout stays in `web/style.css`.
- `npm run build` checks TypeScript modules and bundles the Vue client into `dist/`. The production Node server serves those assets and the photo API. Restart the server after changing the catalog.

## Native apps

- **iOS 17 or newer** — Open `ios/Sesame.xcodeproj` in Xcode. The Sesame target uses `http://localhost:8787` for the iOS Simulator. The project is included. Regenerate it with `xcodegen generate` inside `ios` only after changing `project.yml` or the source file list.
- **Android 8 or newer** — Open `android` in Android Studio. Use JDK 21, Android SDK 37 and a local Gradle 9.6.0 installation. The project uses Android Gradle Plugin 9.4.0 and has no wrapper. From `android`, run `gradle :app:assembleDebug` to compile. The Android emulator reaches the Mac at `http://10.0.2.2:8787`.

A physical phone cannot reach the Mac through its own loopback address. These defaults are for development on one computer. The local server has no accounts, uploads or writable routes.

## Photo API

[GET /api/photos](http://127.0.0.1:8787/api/photos) returns a `photos` array in display order. Each entry has a stable `id`, `title`, `location`, `alt`, `image` and `thumbnail`. The last two fields are paths relative to the server origin. The clients use the ID to keep saved photos associated with the right image after reordering.

The demo includes Moraine Lake, Higashiyama and The Quiraing. Git tracks these three JPEGs, their thumbnails and the catalog. Other photos and previews stay local. On startup the server skips catalog entries missing either file. Back up local photos separately.

To add a photo, add a unique lowercase ID to [the catalog](photos/catalog.json). Put a JPEG at `photos/<id>.jpg` and a small preview at `photos/thumbs/<id>.jpg`. Keep the full image near 2160 pixels on the long side to limit mobile memory usage. Run the tests and restart the server.

The sample landscapes come from [Unsplash](https://unsplash.com/license). The catalog includes each original image URL. The photos retain their own license. Titles and location captions are illustrative sample data.
