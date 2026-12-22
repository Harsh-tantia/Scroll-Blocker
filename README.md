# Scroll Blocker

An Android app that helps you stay off endless scrolling. White and grey look, with a night mode.

No login, no internet access, no third-party libraries. Nothing leaves your phone.

## What it does

- **Blocks Instagram Reels and YouTube Shorts.** Opening them sends you away.
- **Instagram Home and Search** can be blocked too. You are sent to Messages instead of a "blocked" page.
- **Screen-time limit.** After your daily limit (default 4 hours of screen-on time) a **24-hour lock** starts. During a lock every app is blocked except your allowed apps. There is no way to undo a lock from the app.
- **Timer.** Start a lock right now for 30 minutes to 4 hours. It cannot be cancelled.
- **Choose apps yourself** (Apps tab). Two modes:
  - *Block all except ticked*: during a lock everything is blocked except the built-in allowed apps, payment apps and the apps you tick.
  - *Block only ticked*: only the apps you tick are blocked. An extra switch blocks them all the time, not only during a lock.
- **Payment safe.** Payment and banking apps (BHIM, Google Pay, PhonePe, Paytm, bank apps and similar) are never blocked. For 5 minutes after you use one, browsers are allowed too, so bank and OTP pages can finish.
- **Ad blocker** (Home screen). Turns on system-wide ad and tracker blocking through Private DNS (AdGuard DNS). It stays on until you switch it off in the app.
- **Night mode.** The moon/sun button at the top left.

Settings, the app list and the lock cannot be changed while a lock is running.

### Built-in allowed apps

Phone, Messages, Contacts, Camera, Gallery & Photos, Settings, Calculator, Clock, Calendar, Notes, ChatGPT, Instagram, WhatsApp, BHIM UPI, Rapido, Where is my train, Telegram, Gmail, Google Meet, Canva, Google Maps, Find Hub, plus the home screen, keyboard and system pop-ups the phone needs.

If an allowed app gets blocked by mistake, the Home screen shows **Last blocked app: ...**. Add that app on the Apps tab (tick it in *Block all except ticked* mode), or add its package name to `ALLOWED_EXACT` in `ScrollBlockerService.kt`.

## Build the APK

**On GitHub (no computer needed):** every push runs the *Build APK* workflow. Open **Actions**, open the latest green run and download **ScrollBlocker-apk** from *Artifacts*.

**On a computer:** open the project in Android Studio, then **Build > Build APK(s)**. The file is at `app/build/outputs/apk/debug/app-debug.apk`.

Install it on your phone (install over the old version to keep your settings).

## Turn it on (one time)

1. Open **Scroll Blocker** and tap the gear icon (or the big circle) to open Accessibility settings.
2. Find **Scroll Blocker** and switch it on.

### If the switch is greyed out ("Restricted setting")

Android 13+ restricts accessibility for apps installed from an APK file:

1. Long-press the app icon, then **App info**.
2. Tap the three dots (top right), then **Allow restricted settings**.
3. Go back to Accessibility settings and switch it on.

## Ad blocker

Android does not let an app remove ads from other apps directly. This app uses the safe built-in way: **Private DNS** set to `dns.adguard-dns.com`, which refuses to look up known ad and tracker servers. It works in apps and browsers, on Wi-Fi and mobile data.

**Without extra setup:** turn the switch on. The app copies the address and opens Settings. Choose *Private DNS provider hostname*, paste the address and Save. To turn it off, choose *Off* or *Automatic* there.

**One-tap on/off (optional):** grant the app one extra permission once, from a computer with USB debugging on:

```
adb shell pm grant com.scrollblocker.app android.permission.WRITE_SECURE_SETTINGS
```

After that the switch sets Private DNS by itself, and the app puts it back if something changes it while the switch is on.

What it cannot do: ads that come from the same servers as the content (for example YouTube video ads or Instagram feed ads) are not removed. If a VPN app is running, or a payment or website acts strangely, switch the ad blocker off and try again.

## Why a payment might fail, and what was changed

Earlier versions blocked every app that was not on the allowed list, including payment apps other than BHIM, and bank pages that open in a browser. Now:

- Payment and banking apps are always allowed.
- Browsers are allowed for 5 minutes after a payment or banking app was used.
- Google Play services, which draws the UPI and sign-in pop-ups, is always allowed.

If a payment still fails during a lock, send the package name shown under **Last blocked app** and it can be added.

## Limits

- Anyone can still switch the app off in Accessibility settings or uninstall it. It stops impulse use, not a determined bypass.
- Reinstalling resets the counter and a running lock.
- Instagram and YouTube sometimes rename internal view IDs. If Reels blocking stops working after an update, update the ID lists at the bottom of `ScrollBlockerService.kt`. The "selected Reels / Shorts tab" check works as a backup.
