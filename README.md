# LiFiProject (Android / Kotlin)

Phone ki **flashlight** blink karke text data bhejne wala LiFi (Visible Light
Communication) app. Original Kodular app ka **same logic** — bas native Android
mein, aur keyword list easily editable.

## Kaise kaam karta hai (logic)
1. TextBox mein data daalo (ya neeche ke chip pe tap karke fill karo).
2. **Send** dabao.
3. Har character 8-bit ASCII binary mein convert hota hai.
4. Flashlight blink karta hai: **bit 1 = ON, bit 0 = OFF**, har bit `BIT_DURATION_MS` tak.
5. Data se pehle ek **START sync pulse** jata hai, har character ke beech chhota gap.

> Note: original APK static (Kodular) tha, isliye uski exact blink-timing recover
> nahi hoti. Yahan ek clean binary scheme use kiya hai jo in apps ka standard hai —
> receiver ke hisaab se `BIT_DURATION_MS` tune kar lena.

## Keyword add/edit kaise kare  ⭐
`app/src/main/java/com/lifi/project/MainActivity.kt` kholo, bilkul upar:

```kotlin
private val quickKeywords = listOf(
    "hi",
    "hello",
    ...
    "your new keyword here"   // <- naya keyword yahan add karo
)
```
Bas ek line jodo — app mein apne aap ek tappable chip ban jayega.

## APK kaise banaye — 3 tarike

### Tarika 1: GitHub Actions (sabse aasan, computer pe kuch install nahi karna) ⭐
1. GitHub pe ek naya repo banao.
2. Is project ki saari files us repo me daal do (push karo).
3. Repo ke **Actions** tab pe jao — "Build APK" workflow apne aap chal jayega
   (ya "Run workflow" dabao).
4. Workflow green hone ke baad, us run ke neeche **Artifacts** section se
   `LiFiProject-debug-apk` download karo. Usme `app-debug.apk` milega.
5. APK phone pe copy karke install kar lo (Unknown sources allow karna padega).

### Tarika 2: Android Studio
1. **Android Studio** mein `LiFiProject` folder kholo (File > Open).
2. Gradle sync hone do (pehli baar dependencies download karega — internet chahiye).
3. APK: `Build > Build Bundle(s)/APK(s) > Build APK(s)`.
   Output: `app/build/outputs/apk/debug/app-debug.apk`.
4. Ya phone connect karke (USB debugging ON) **Run ▶** — seedha install ho jayega.
   Emulator me flashlight nahi hoti, **asli phone** use karo.

### Tarika 3: Command line (agar Android SDK installed hai)
```bash
export ANDROID_SDK_ROOT=/path/to/android/sdk
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

> APK is sandbox ke andar pre-build nahi kar paya kyunki yahan Google/Maven
> servers block hain (Android SDK download nahi hota). Isliye upar ke kisi ek
> tarike se build karna hoga — Tarika 1 me aapko sirf GitHub account chahiye.

## Timing tune karna
App mein ek "Blink interval (ms)" field hai — speed badalne ke liye. Code mein
default aur sync/gap values `MainActivity.kt` ke upar constants mein hain:
`BIT_DURATION_MS`, `START_PULSE_MS`, `BYTE_GAP_MS`.

## Requirements
- Android Studio (latest)
- minSdk 23 (Android 6.0), target 34
- Flashlight wala real device
