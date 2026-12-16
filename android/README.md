# IPTV Player für Android / Fire TV

Dieselbe Oberfläche (`../app`) und derselbe Dienst (`../service`) wie unter webOS, in einer Android-App:

- Die Oberfläche läuft in einer durchsichtigen WebView.
- Der Dienst läuft mit [nodejs-mobile](https://github.com/nodejs-mobile/nodejs-mobile) im App-Prozess (Port 8766).
- Das Video spielt ExoPlayer (Media3) unter der WebView.

## Bauen

Benötigt JDK 17, Gradle 8.9, Android-SDK (Plattform 34, Build-Tools 34, NDK 27.2.12479018, CMake 3.22.1) und das entpackte `nodejs-mobile-v18.20.4-android.zip`.

```bash
export ANDROID_HOME=/pfad/zum/sdk
gradle -p android assembleDebug -PnodejsMobileDir=/pfad/zu/nodejs-mobile
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

Unterstützt ab Android 7.0 (ARM 32 und 64 Bit).

## Fernbedienung

Die Menü-Taste (☰) ersetzt die Farbtasten (Favorit, voriger Sender, neu laden, Suche/Details). Play/Pause wechselt zum vorigen Sender.

## Einrichten

App starten und die angezeigte Adresse `http://<TV-IP>:8766/` im Browser öffnen. Ein App-Update behält die Einstellungen, eine Deinstallation löscht sie.
