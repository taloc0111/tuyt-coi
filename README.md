<p align="center"><img src="docs/images/banner.jpg" alt="Tuýt Còi: TV time for kids" width="480"></p>

# Tuýt Còi: TV time for kids

**🇻🇳 [Hướng dẫn sử dụng tiếng Việt](HUONG-DAN.md)**

Tuýt Còi ("blow the whistle" in Vietnamese) limits how long children watch **Android TV and Google TV**. When time is up, a rooster referee blows the whistle and locks the screen. More time needs the parents' PIN.

It is free, has no ads or accounts, and works without the Internet. The screens are in Vietnamese and English.

| Time left | Time is up |
| --- | --- |
| ![Home screen with the rooster referee and the time left](docs/images/dashboard-en.jpg) | ![Lock screen shown when time is up](docs/images/lock-en.jpg) |

## Features

- **A profile for each child.** Up to five children, each with their own minutes and 4-digit code. When one runs out, only that child is locked. Watching together can use each child's time or its own minutes.
- **Three levels per app.** *No limit*, *Timed* or *Blocked* (needs the parents' PIN). Preinstalled apps are included, and newly installed apps are timed automatically.
- **Schedules.** Daily limits, bedtime, nap and homework hours, holidays and eye breaks.
- **Hard to switch off.** TV settings, Google Play and the uninstall prompt all ask for the PIN. The app can also hide its own icon.
- **A PIN children cannot copy.** Parents can use one-time codes from an authenticator app instead of typing a fixed PIN in front of the TV.
- **Control from a phone.** Scan a QR code to enter the PIN or add time from any phone on the same Wi-Fi.

| Levels per app | Phone page |
| --- | --- |
| ![App list with the levels No limit, Timed and Blocked](docs/images/apps-en.jpg) | ![Phone page showing the time left for each child](docs/images/phone-en.jpg) |

## Quick start

1. On the TV, install **Downloader** by AFTVnews from Google Play.
2. Open it, enter `github.com/taloc0111/tuyt-coi/releases/latest/download/Tuyt-Coi.apk` and choose **Go**. Allow Downloader to install unknown apps when the TV asks, then install. You can also get the APK from [Releases](../../releases/latest) and copy it with a USB stick.
3. Open Tuýt Còi and choose English under **Ngôn ngữ / Language**.
4. Allow **Display over other apps** and **Usage access**. Turn on **Device admin** if the TV offers it.
5. Choose **Finish**, set a 6-digit PIN, then choose **Hide (recommended)**.
6. To open the app again, open TV Settings, enter the PIN and choose **Open Tuýt Còi Settings**.
7. Under **Children**, add each child. Under **Apps**, set Netflix, browsers and other video apps to **Timed**. Set Downloader to **Blocked**, because it includes a web browser.

To update, repeat steps 1 and 2. That address always has the newest version. PINs, profiles and watch time are kept.

If you use *Nhắc Con • YouTube Guard*, uninstall it first. The two apps would lock the TV twice.

<details>
<summary>The TV hides the permission pages, or you forgot the PIN</summary>

Use a computer with [ADB](https://developer.android.com/tools/adb) that the TV already trusts. To allow the two permissions:

```text
adb shell appops set com.tuytcoi.tv SYSTEM_ALERT_WINDOW allow
adb shell appops set com.tuytcoi.tv GET_USAGE_STATS allow
```

If you forgot the PIN, pause the app, clear its data in TV Settings, then set it up again:

```text
adb shell appops set com.tuytcoi.tv GET_USAGE_STATS ignore
```

</details>

## Good to know

- The app does not know who is sitting in front of the TV. Time goes to the child whose code was entered.
- It limits time, not content, and cannot tell short videos from long ones. Use YouTube Kids or a supervised account for that.
- Consoles and boxes on HDMI usually cannot be timed.
- There is a short gap after the TV starts before the lock is active.
- Some makers use their own settings page, which may not ask for the PIN. Try it on your TV.
- Tested on an Android TV 14 emulator and one Xiaomi TV. Reports from real TVs are welcome.

## Privacy

Everything stays on the TV. The app sees which app is open, not what is being watched. PINs are stored as salted PBKDF2 hashes.

Network access is only used for the phone page. That page is off by default and answers only devices on the home network. It uses plain HTTP, so prefer one-time codes to the fixed PIN there.

## Build

You need JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME`, then run this in the project folder:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The APK is in `app/build/outputs/apk/debug`. It allows a much shorter daily limit, for testing.

`./gradlew assembleRelease` signs the APK when `signing/tv.jks` (alias `tv`) and `signing/password` exist. Git ignores both files. Keep a backup and never share them: without that key you cannot publish updates, and anyone who has it can.

## Credits and licence

Made by **Loc Ta (Tạ Lộc)**, based on [Nhắc Con](https://github.com/lekkmphi/nhac-con-youtube-guard) by Lê Kim Phi. Released under the [MIT licence](LICENSE); keep both copyright lines when you share it.

The banner uses the [Baloo 2](https://github.com/EkType/Baloo2) typeface (SIL Open Font License).

This is an independent project, not affiliated with Google or YouTube.
