# CleanTom ✨

Phone-er oproyojonio jinish khuje ber kore — lukano app, bloatware, boro file,
purano download. **Kono kichu nije nije delete hoy na**, prottek delete-er age
tumi confirm korba.

Light, fresh, premium UI: leaf-green mascot theme, cute original robot
character (leaf sprout, smiling — Compose Canvas-e aka), soft gradient
background, glass card, storage ring, boro Smart Clean button, 2x2 tool
card (Junk Cleaner / App Manager / Storage / Duplicate Finder), scanning
screen-e magnifier-hate mascot, scan sheshe result screen. Bengali +
English label. No ads, no tracking, no fake "RAM booster" / "CPU cooler"
— jegula asole kaj kore na, ogula ei app-e nai.

## Ki ki kore

- **Sob app list** — user app, system app, lukano app, disabled app shob
  (`QUERY_ALL_PACKAGES`). Icon, package name, size, System/User badge.
- **Bloatware sondeho** — preinstalled app jegula kokhono use hoy nai.
- **Last used** — Usage Access permission dile kon app kobe use hoise dekhay.
- **Junk cleaner (Smart Clean)** — temp/log/backup/partial file, khali
  (0-byte) file, Downloads-e pore thaka purano APK, 90+ diner purano
  download, duplicate barati copy — scan kore category onujayi dekhay.
  Nirapod junk (temp/khali + purano APK) age theke select thake, bakita
  nije tick dite hoy; delete-e system confirmation dialog ashe.
- **Boro file** — 10 MB+ file MediaStore diye khuje, select kore delete
  (system confirmation dialog ashe).
- **Purano download** — Download folder-e 90+ diner purano file.
- **Duplicate finder** — ek-i size + extension-er file group kore, prothom
  copy rekhe baki gula delete-er jonno dekhay (nije miliye confirm korte hobe).
- User app **Uninstall** button, system app-er jonno **Settings / Disable**
  guidance (system app uninstall kora jay na, Android-er niyom).

## Home-screen Widget 🧹

Home screen-e long-press → Widgets → **CleanTom জাঙ্ক পরিষ্কার** widget ta boshao.
Widget-e khali jayga % dekhabe, ar boro **"জাঙ্ক পরিষ্কার করো"** button-e
tap korle prothome screen-er char kinara **edge lighting-er moto jolbe**
(mint/sky/coral gradient ghure ghure flow korbe, ~2 second), tarpor ei
app-er nijer temp junk + khali folder porishkar hoye app khule soja
**junk scan** start hobe — temp file, purano download/APK, duplicate
khuje result dekhabe, tumi confirm korlei delete hobe.

Sotti kotha: junk mane j file gula sotti pawa jay (MediaStore diye).
Android-er niyome ekta app onno app-er private cache nije delete korte
pare na (root chara), tai "sob cache gayeb" vua dabi ei app kore na.

**Chhoto widget-o ase (2x1):** Widgets list-e **"CleanTom (ছোট)"** —
gol gradient sparkle button + "CleanTom" lekha + chhoto kore khali
jayga %. Tap korle boro widget-er motoi edge lighting jolbe, tarpor
junk scan start hobe. Jayga kom thakle eitai boshao.

## Build / Install (Android Studio)

1. Android Studio khulo → **Open** → ei folder select koro.
2. Gradle sync hote dao (prothombar internet lagbe).
3. Phone-e **USB debugging** on kore cable lagao, ba emulator nao.
4. Uporer **Run ▶** button chap dao. App phone-e install hoye jabe.

APK banate: **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
APK paba `app/build/outputs/apk/debug/` folder-e. Oita phone-e pathiye
install korlei hobe (unknown source allow korte hote pare).

Command line-e (Android SDK thakle):

```bash
./gradlew assembleDebug
```

> Note: `gradle/wrapper/gradle-wrapper.jar` repo-te nai. Android Studio
> project khulle nijei wrapper baniye ney. Command line use korte chaile
> age `gradle wrapper` chaliye nao.

## Permission gula keno lage

| Permission | Keno |
|---|---|
| `QUERY_ALL_PACKAGES` | Lukano/system app shoho sob app dekhte |
| Media (images/video/audio) | Boro file khujte |
| Usage Access (optional) | Last-used date dekhte |
| `REQUEST_DELETE_PACKAGES` | Uninstall screen khulte |

Play Store-e tulte gele `QUERY_ALL_PACKAGES` niye Google-er restriction ase —
personal use / sideload-er jonno thik ase.

## Tech

Kotlin + Jetpack Compose + Material 3, minSdk 26, targetSdk 35.

Made for Motasim (neel-kuhok) 🇧🇩

## APK download (auto-build)

Prottek push-e GitHub nijei APK banay. Download korte:

1. Repo-r **Actions** tab-e jao
2. Latest **Build APK** run-ta kholo (green tick mane ready)
3. Niche **Artifacts** theke **phone-cleaner-apk** download koro
4. Zip khulle bhitore `app-debug.apk` paba — phone-e install koro
