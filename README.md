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

For development, run `npm run dev` in place of `npm start`. Vite reloads the Vue client as you edit it. Both modes serve the same photo API and use the same local address. Keep the same hostname and port to retain browser favorites. To change the port, set `PORT` and enter the matching address in Sesame on iOS or Android.

## Web client

- `web/App.vue` renders the controls, gallery and status messages. `PhotoPage.vue` handles lazy loading and individual image retries. `PhotoChoices.vue` renders the shared gallery and filmstrip buttons.
- `web/library.ts` is the Pinia store for the catalog, current selection, fit mode and saved IDs. It reads and writes the existing `sesame.saved` key in localStorage.
- `web/usePhotoNavigation.ts` coordinates scroll snapping, keyboard shortcuts, resizing and gallery selection. The layout stays in `web/style.css`.
- `npm run build` checks TypeScript modules and bundles the Vue client into `dist/`. The production Node server serves those assets and the photo API. Restart the server after changing the catalog.

## Native apps

- **iOS 17 or newer** — Open `ios/Sesame.xcodeproj` in Xcode. The Sesame target uses `http://127.0.0.1:8787` in the iOS Simulator. Start `npm run dev` or `npm start` first. The project is included. Regenerate it with `xcodegen generate` inside `ios` only after changing `project.yml` or the source file list.
- **Android 8 or newer** — Open `android` in Android Studio. Use JDK 21, Android SDK 37 and a local Gradle 9.6.0 installation. The project uses Android Gradle Plugin 9.4.0 and has no wrapper. From `android`, run `gradle :app:assembleDebug` to compile. The Android Emulator defaults to `http://10.0.2.2:8787`. For emulator-only use, start `npm run dev` or `npm start` on the Mac. If Sesame asks for a server, enter the emulator address on the connection screen.

### Connect an Android phone, iPhone or tablet

1. Connect the device and Mac to the same trusted Wi-Fi network. In the Sesame repository on the Mac, run **one** command, `npm run android:server` or `npm run ios:server`. Both start the same server for all clients. If Wi-Fi uses an interface other than `en0`, find it with `networksetup -listallhardwareports` and pass its name, for example `npm run android:server -- en1`.
2. Open Sesame. On Android, use the debug build to connect over Wi-Fi. On a physical device, enter the **device address** printed in Terminal and tap **Connect**. Allow local network access if prompted. The app remembers the successful address for the catalog, photos and thumbnails. If the Mac's IP changes, edit the address on the retry screen.
3. Press Control-C to stop sharing. Anyone who can reach the device server can read all available catalog photos without a password.

| Client | Default address |
| --- | --- |
| Mac browser | [http://localhost:8787](http://localhost:8787) |
| Android Emulator | `http://10.0.2.2:8787` |
| iOS Simulator | `http://127.0.0.1:8787` |
| Physical device | The Mac's Wi-Fi address printed in Terminal |

On a phone, localhost points to the phone itself. The website stays on the Mac's loopback interface. If Vite is already running on that port, you can keep using it. The Wi-Fi address serves only the API and photos, so its root URL returns 404.

To test from the phone, append `/api/photos` to the printed device address and open it in the phone's browser. If it fails, check the Mac firewall and whether the network allows devices to communicate. On iOS, check **Settings → Privacy & Security → Local Network** if the browser works but Sesame cannot connect.

## Photo API

[GET /api/photos](http://127.0.0.1:8787/api/photos) returns a `photos` array in display order. Each entry has a stable `id`, `title`, `location`, `alt`, `image` and `thumbnail`. The last two fields are paths relative to the server origin. The clients use the ID to keep saved photos associated with the right image after reordering.

The demo includes Moraine Lake, White Sands, Higashiyama, Morning Tide and The Quiraing. Swipe between these photos to compare captions over bright and dark backgrounds. Git tracks these five JPEGs, their thumbnails and the catalog. Other photos and previews stay local. On startup the server skips catalog entries missing either file. Back up local photos separately.

To add a photo, add a unique lowercase ID to [the catalog](photos/catalog.json). Put a JPEG at `photos/<id>.jpg` and a small preview at `photos/thumbs/<id>.jpg`. Keep the full image near 2160 pixels on the long side to limit mobile memory usage. Run the tests and restart the server.

The sample landscapes come from [Unsplash](https://unsplash.com/license). The catalog includes each original image URL. The photos retain their own license. Titles and location captions are illustrative sample data.
