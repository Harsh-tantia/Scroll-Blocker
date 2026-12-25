# Scroll Blocker

An Android app that helps you stay off endless scrolling. White and grey look, with a night mode.

No login, no internet access, no third-party libraries. Nothing leaves your phone.

## What it does

- **Blocks Instagram Reels and YouTube Shorts.** Opening them sends you away.
- **Instagram Home and Search** can be blocked too. You are sent to Messages instead of a "blocked" page.
- **Choose the apps to block (Apps tab).** Tick any installed app. Common entertainment apps are ticked by default.
  - Ticked apps are blocked during a lock.
  - Switch on *Block them all the time* to block them right now as well.
- **Screen-time limit.** After your daily limit (default 4 hours of screen-on time) a **24-hour lock** starts and your ticked apps are blocked. There is no way to undo a lock from the app.
- **Timer.** Start a lock right now for 30 minutes to 4 hours. It cannot be cancelled.
- **Uninstall protection.** See below.
- **Ad blocker.** See below.
- **Night mode.** The moon/sun button at the top left.
- **Intro slides.** Four slides explain the app the first time you open it, the last one says that no data is saved. Tap the app title to see them again.
- **No scrolling.** Every screen fills the display. On the Apps tab swipe left or right for more apps, or use the search box.

Settings and the app list cannot be changed while a lock is running.

## Uninstall protection (security question)

Switch it on from the Home screen. You type a secret answer to the question **"What's your favourite app?"**. The answer is stored only as a hash.

After that, these need the answer first:

- uninstalling the app (long-press menu, drag to Uninstall, Settings, Play Store)
- Force stop / Disable in app settings
- switching the Accessibility service off
- deactivating the device administrator

When you open one of those screens the app sends you home and shows the question. A right answer unlocks things for **5 minutes**. Three wrong answers lock the question for 10 minutes. To switch the protection off, answer the quiz first, then use the switch.

How it works: the app is made a *device administrator* (Android shows a pop-up to confirm), which makes Android refuse to uninstall it, and the Accessibility service catches the screens that uninstall or switch it off.

Limits: this is a speed bump for impulse decisions, not a vault. Booting into safe mode, a factory reset, or removing it with a computer (adb) can still remove the app. Some phone brands word those Settings screens differently, so test it once: open the app info page and check that the question appears.

## Ad blocker

Android does not let an app remove ads from other apps directly. This app uses the safe built-in way: **Private DNS** set to `dns.adguard-dns.com`, which refuses to look up known ad and tracker servers. It works in apps and browsers, on Wi-Fi and mobile data.

**Without extra setup:** turn the switch on. The app copies the address and opens Settings. Choose *Private DNS provider hostname*, paste the address and Save. To turn it off, choose *Off* or *Automatic* there.

**One-tap on/off (optional):** grant the app one extra permission once, from a computer with USB debugging on:

```
adb shell pm grant com.scrollblocker.app android.permission.WRITE_SECURE_SETTINGS
```

After that the switch sets Private DNS by itself, and the app puts it back if something changes it while the switch is on.

What it cannot do: ads that come from the same servers as the content (for example YouTube video ads or Instagram feed ads) are not removed. If a VPN app is running, or a website acts strangely, switch the ad blocker off and try again.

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

## Limits

- Without uninstall protection, anyone can switch the app off in Accessibility settings or uninstall it.
- Reinstalling resets the counter and a running lock.
- If an app you ticked is still opening, the Home screen shows **Last blocked app** for the last one that was caught.
- Instagram and YouTube sometimes rename internal view IDs. If Reels blocking stops working after an update, update the ID lists at the bottom of `ScrollBlockerService.kt`. The "selected Reels / Shorts tab" check works as a backup.
