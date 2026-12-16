# Pocket Touch Lock (Qora Ekran)

Android uchun boshqa ilovalar (masalan, YouTube) ustidan qora ekran qoplamasini yoyuvchi, tasodifiy bosilishdan himoya qiluvchi va AMOLED ekranlarda batareya quvvatini tejovchi ilova.

## Asosiy imkoniyatlar

- **Qora ekran qoplamasi (`SYSTEM_ALERT_WINDOW`):** `#000000` to'liq qora qatlam ekrandagi barcha teginishlarni bloklaydi, lekin fon ilovasi (masalan, YouTube) to'xtamasdan ishlashda davom etadi.
- **Bildirishnoma va navigatsiya paneli ochiq qoladi:** Yuqoridagi bildirishnoma pardasini tushirish va pastki navigatsiya tugmalaridan foydalanish imkoniyati saqlanadi.
- **Tezkor sozlamalar tugmasi (`TileService`):** Bildirishnoma paneli yonida alohida "Qora ekran" ikonchasi chiqib turadi (Android 13+ da ilova ichidan 1 bosishda qo'shish mumkin).
- **Tasodifiy ochilishdan himoya:** Qulfdan chiqarish uchun **2 marta tez bosish (Double-Tap)** yoki **bosib turish (Long-Press)** rejimlari.
- **AMOLED burn-in himoyasi:** Ekranda doimiy yonib turadigan element yo'q; soat va qulf belgisi faqat ekranga tekkanda 2.5 soniyaga va har safar biroz boshqa joyda paydo bo'ladi.
- **Energiya tejamkorligi:** Qora ekran yoqilganda yorqinlik avtomatik minimal darajaga tushiriladi, yopilganda esa avvalgi holatga qaytadi.
- **Qo'ng'iroq kelganda avtomatik ochilish (Android 12+):** Telefon jiringlaganda qora qatlam avtomatik yopiladi (`READ_PHONE_STATE` ruxsatisiz, `AudioManager` orqali).

## Loyiha tuzilmasi

```text
pocket-touch-lock/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/temurbek/pockettouchlock/
│       │   ├── data/
│       │   │   ├── OverlayStateHolder.kt
│       │   │   └── PreferencesManager.kt
│       │   ├── service/
│       │   │   ├── BlackScreenService.kt
│       │   │   └── BlackScreenTileService.kt
│       │   └── ui/
│       │       └── MainActivity.kt
│       └── res/
│           ├── drawable/
│           ├── layout/
│           ├── mipmap-anydpi-v26/
│           └── values/
├── build.gradle.kts
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
└── settings.gradle.kts
```

## Ishga tushirish (Android Studio)

1. **Android Studio** (Ladybug 2024.2+ yoki yangiroq) orqali ushbu papkani oching.
2. Gradle sinxronizatsiyasi tugashini kuting (`minSdk = 26`, `compileSdk = 35`).
3. Android telefoningizni USB orqali ulang va **Run** tugmasini bosing.
4. Ilovaga kirib kerakli ruxsatnomalarni bering va **"Tezkor panelga qo'shish"** tugmasi orqali bildirishnoma paneliga ikonchani joylashtiring.

## GitHub repozitoriyga yuklash

```bash
git clone https://github.com/temurbek43/pocket-touch-lock.git
cd pocket-touch-lock
# Ushbu arxiv ichidagi barcha fayllarni shu papkaga nusxalang
git add .
git commit -m "feat: add Pocket Touch Lock Android app (overlay, quick settings tile, settings)"
git push origin main
```

## Mualliflar (Authors)

- **Seyitkamilov Temurbek** — loyiha egasi ([@Temurbek43](https://github.com/Temurbek43))
- **Jumanazarova Anabibi** — hammuallif (collaborator)
- **Omonova Sabina** — hammuallif
