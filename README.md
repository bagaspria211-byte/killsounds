# Kill Sounds (Fabric, Minecraft 1.21.11)

Mod client-side: putar suara .mp3 buatanmu setiap kali KAMU membunuh sesuatu.

## Cara pakai
1. Taruh file `.mp3` di `.minecraft/killsounds/` (mis. `.minecraft/killsounds/headshot.mp3`).
2. Di game tekan tombol **K** (default) untuk buka menu. Tombol bisa diganti di
   Options > Controls > Key Binds > "Kill Sounds".
3. Pilih sound, atur volume (0-150), tes dengan tombol "Play (Test)".
4. Kill oleh pemain lain tidak memutar suara. Kill lagi saat suara masih berbunyi = diputar ulang dari awal.

Setting disimpan di `.minecraft/config/killsounds.json`.

## Build
Butuh JDK 21.

    ./gradlew build        (Windows: gradlew.bat build)

Hasil: `build/libs/killsounds-1.0.0.jar` -> taruh di `.minecraft/mods/` bersama Fabric API 0.141.x untuk 1.21.11.
Untuk tes dari IDE: `./gradlew runClient`.

## Catatan
- Volume di atas 100% adalah penguatan digital; file yang sudah keras bisa pecah/clipping.
- Kill dihitung kalau target yang kamu pukul mati dalam 5 detik setelah pukulan terakhir.
  Kill pakai panah/projectile belum dideteksi (cuma serangan langsung).
