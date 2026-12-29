<p align="center"><img src="branding/gocast_logo_sm.png" width="120" alt="gocast"></p>

# gocast

**Your Android phone's screen and sound, in a window on your PC.**

No account and no cables. Open gocast on the PC, connect from the phone, and you're casting.

**[Download for Windows and Android](https://github.com/dimitarpst/gocast/releases/latest)**

![The gocast window on the PC, with a QR code and a 4-character code to connect the phone](docs/pairing.png)

## How it works

1. Run **gocast** on your Windows PC.
2. Open **gocast** on your Android phone.
3. Scan the QR code, or find the PC over Wi-Fi or Bluetooth and enter the code it shows.
4. Share your screen. What you see and hear on the phone plays on the PC.

Phone and PC don't have to be on the same Wi-Fi. If the network hides them from each other, a small Cloudflare
server passes the setup messages. The screen and sound go over WebRTC.

## Downloads

| Platform | File |
|----------|------|
| **Windows** | Setup `.exe` |
| **Android** | `.apk` |

Both are on the [releases page](https://github.com/dimitarpst/gocast/releases/latest). The app checks GitHub for newer
versions. [docs/releases.md](docs/releases.md) covers building and checking the Windows setup.

## Repository

| Path | What |
|------|------|
| `android/` | Phone app |
| `desktop/` | Windows app |
| `protocol/` | Kotlin Multiplatform connection messages and pairing rules shared by both apps |
| `cast-site/` | Join links for `cast.govrse.app` |
| `cloud/signal/` | Cloudflare Worker that passes setup messages between phone and PC |
| `branding/` | Logos and marks |

## Develop

For Windows + USB-connected phone testing, double-click one of these files:

- **Refresh Phone.cmd**: update and reopen the phone app.
- **Refresh PC.cmd**: rebuild and reopen the PC app.
- **Refresh Both.cmd**: refresh both apps.

The command-line equivalent is:

```powershell
.\scripts\dev.ps1
```

This updates **gocast Dev** on the phone without uninstalling, restarts the desktop
development window, and records the build label in the refresh output. See
[local development testing](docs/development.md) for setup, logs and focused refreshes.

Open `android/` or `desktop/` as before. Both builds include `protocol/` automatically;
each uses its existing Kotlin version. Run `./gradlew :protocol:jvmTest` from either
app directory to check handshake and join-link compatibility.

**Desktop**

```bash
cd desktop
./gradlew :desktopApp:run
```

**Android**

Open `android/` in Android Studio, or:

```bash
cd android
./gradlew :app:installDebug
```

Release APK (needs local `keystore.properties`, see `keystore.properties.example`):

```bash
cd android
./gradlew :app:assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk`

## License

[MIT](LICENSE)
