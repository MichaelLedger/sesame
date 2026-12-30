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

For development, run `npm run dev` in place of `npm start`. Vite reloads the Vue client as you edit it. Both modes serve the same photo API and use the same local address. Keep the same hostname and port to retain browser favorites. To change the port, set `PORT`, enter the matching address in Sesame on iOS, and update the Android base URL.

## Web client

- `web/App.vue` renders the controls, gallery and status messages. `PhotoPage.vue` handles lazy loading and individual image retries. `PhotoChoices.vue` renders the shared gallery and filmstrip buttons.
- `web/library.ts` is the Pinia store for the catalog, current selection, fit mode and saved IDs. It reads and writes the existing `sesame.saved` key in localStorage.
- `web/usePhotoNavigation.ts` coordinates scroll snapping, keyboard shortcuts, resizing and gallery selection. The layout stays in `web/style.css`.
- `npm run build` checks TypeScript modules and bundles the Vue client into `dist/`. The production Node server serves those assets and the photo API. Restart the server after changing the catalog.

## Native apps

- **iOS 17 or newer** — Open `ios/Sesame.xcodeproj` in Xcode. The Sesame target uses `http://127.0.0.1:8787` in the iOS Simulator. Start `npm run dev` or `npm start` first. The project is included. Regenerate it with `xcodegen generate` inside `ios` only after changing `project.yml` or the source file list.
- **Android 8 or newer** — Open `android` in Android Studio. Use JDK 21, Android SDK 37 and a local Gradle 9.6.0 installation. The project uses Android Gradle Plugin 9.4.0 and has no wrapper. From `android`, run `gradle :app:assembleDebug` to compile. The Android emulator reaches the Mac at `http://10.0.2.2:8787`.

### Connect an iPhone or iPad

On a physical device, localhost points to the device itself. Run `npm run ios:server` on your Mac using a trusted private Wi-Fi network. This starts both the [Mac website](http://localhost:8787) and a read-only photo server for the phone. Devices that can reach this server can read your local photos without a password. The website stays on loopback. If Vite is already running on that port, you can keep using it.

1. Connect the device and Mac to the same Wi-Fi network.
2. From the Sesame repository on your Mac, run `npm run ios:server`. It uses the private IPv4 address on `en0` by default. If Wi-Fi is on another interface, find it with `networksetup -listallhardwareports` and pass the name, for example `npm run ios:server -- en1`.
3. In Sesame, enter the iPhone or iPad address printed in Terminal, tap **Connect** and allow **Local Network** access. The app remembers a successful connection and uses that server for the catalog, full photos and thumbnails. If the address changes, enter the new one on the retry screen.
4. Press Control-C in Terminal when finished to stop sharing.

If the phone cannot connect, try opening the printed address with `/api/photos` appended in Safari on the phone. The device server only serves the catalog and photo files, so its root URL returns 404. If Safari cannot reach the catalog, check the Mac firewall and whether the network permits communication between devices. If Safari works, check Sesame’s permission in **Settings → Privacy & Security → Local Network**, then tap **Retry**.

## Photo API

[GET /api/photos](http://127.0.0.1:8787/api/photos) returns a `photos` array in display order. Each entry has a stable `id`, `title`, `location`, `alt`, `image` and `thumbnail`. The last two fields are paths relative to the server origin. The clients use the ID to keep saved photos associated with the right image after reordering.

The demo includes Moraine Lake, Higashiyama and The Quiraing. Git tracks these three JPEGs, their thumbnails and the catalog. Other photos and previews stay local. On startup the server skips catalog entries missing either file. Back up local photos separately.

To add a photo, add a unique lowercase ID to [the catalog](photos/catalog.json). Put a JPEG at `photos/<id>.jpg` and a small preview at `photos/thumbs/<id>.jpg`. Keep the full image near 2160 pixels on the long side to limit mobile memory usage. Run the tests and restart the server.

The sample landscapes come from [Unsplash](https://unsplash.com/license). The catalog includes each original image URL. The photos retain their own license. Titles and location captions are illustrative sample data.
