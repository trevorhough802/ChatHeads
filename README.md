# ChatHeads

Android app that turns notifications from the apps you choose into floating chat heads. Tap a chat head for a rich, themable pop-up that shows the whole message: emoji, pictures, GIFs/stickers and videos, with inline reply and the notification's own actions. Every notification is saved to a searchable, unlimited history.

## Features

- **Per-app control**: pick any installed app, including system apps, with **All on / All off** buttons.
- **Chat heads**: draggable bubbles that snap to the screen edge, show the sender's picture with an app badge and unread count, and are dismissed by dragging onto the ✕ target.
- **Rich pop-up**: full chat conversation (MessagingStyle), big pictures, animated GIFs/WebP stickers and muted autoplaying video. Reply inline, run notification actions, open the app or dismiss.
- **Liquid glass**: translucent panels with a glossy rim and real background blur (Android 12+). Styles: Liquid glass, Frosted, Solid, AMOLED.
- **Theming**: follows the system light/dark setting (or force one), accent colours, optional Material You wallpaper colours, transparency, blur, corner radius and bubble size.
- **Unlimited history**: every notification (and its media) is kept until you delete it. Search and filter by app.

## Install (no Android Studio needed)

Every push is built by GitHub Actions (`.github/workflows/build.yml`).

1. Open the repo's **Actions** tab → latest **Build APK** run → download the **ChatHeads-apk** artifact (a zip containing `ChatHeads.apk`). Builds of `main` are also published to the **latest** release, which you can download straight from your phone.
2. Open `ChatHeads.apk` on your phone and allow installing from that source when asked.
3. Open ChatHeads and grant the two permissions from the Home tab:
   - **Notification access**. On Android 13+ this may be greyed out ("Restricted setting") because the app was installed from a file: go to *Settings → Apps → ChatHeads → ⋮ → Allow restricted settings*, then try again.
   - **Display over other apps**.
4. Use the **Try it** buttons to send a test notification.

All builds are optimised release builds signed with the same key, so new builds install over old ones and keep your history.

## Tech

Kotlin, Jetpack Compose (Material 3), Room, DataStore, Coil (GIF/video frames), Media3 ExoPlayer. `minSdk 26`, `targetSdk 35`.
