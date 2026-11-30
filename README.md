# Titulky PS5

Úprava aplikace **ReCaption** (https://github.com/adusa89/ReCaption, autor VeksCZ) pro Zaoa a kamarády:
české titulky přes hru z PlayStationu 5 na Android TV.

Co je jinak než v ReCaptionu:
- vlastní jméno a ID (`cz.titulkyps5`), aktualizace z vydání tohoto repozitáře,
- nic se neposílá na servery ReCaptionu (hlášení, statistiky, sbírání replik, seznam her),
- vlastní profily her přibalené v aplikaci (`app/src/main/assets/hry-profily.json`),
- telefon ve hře: překlad se při scrollování konverzace posouvá hned, delší konverzace se vejde.

Licence: AGPL-3.0 jako ReCaption (soubor `LICENSE`). Zdrojový kód každé vydané verze je v tomto repozitáři.

**Stažení:** https://github.com/zaoo-star/titulky-ps5/releases/download/latest/TitulkyPS5.apk

[Instalace krok za krokem](NAVOD.md)

V hlavním režimu se počítač s Windows připojí k PS5 přes Remote Play druhým účtem,
přečte a přeloží titulky a pošle je do televize. Obraz hry jde dál přes HDMI.

## Zdrojový kód a testování

- `app/src/main/java/cz/recaption/core` – logika bez Androidu (čtení jen titulků, stabilizace, oblasti, slovník, paměť překladů, texty), pokrytá testy
- `app/src/main/java/cz/recaption` – Android část (spojení s PlayStationem, dekódování videa, ML Kit OCR, offline překlad, překryv, obrazovky)
- `app/src/main/java/com/metallic/chiaki/lib`, `app/src/main/cpp`, `third_party/chiaki-ng` – spojení s PlayStationem (knihovna chiaki-ng, AGPL-3.0; naše úpravy jsou popsané v hlavičkách souborů)
- `app/src/test` – unit testy včetně simulace hraní
- [Sestavení Android aplikace](.github/workflows/build.yml) spouští jednotkové testy, sestaví APK a kontroluje balíček, nativní knihovny a podpisy. Z větve `main` pak publikuje vydání. Tento postup nespouští emulátor Android TV.
- `webos` – ReCaption pro televize LG: televize ukazuje hru s pruhem, titulky jí posílá ReCaption na Androidu; přehled je ve `webos/CTI-ME.md`
- `tizen` – totéž pro televize Samsung (společný kód s LG, nepodepsaný balíček .wgt v APK); přehled je v `tizen/CTI-ME.md`
- `pc` – program pro Windows pro čtení, překlad a odesílání titulků do TV


## Licence a převzatý kód

- Aplikace je pod AGPL-3.0 (kvůli knihovně chiaki-ng), zdrojový kód zůstává veřejný.
- Nahrání aplikace do televize LG z Androidu (`LgInstaller.kt`, `LgVault.kt`, `LgDevMode.kt`,
  `core/LgInstall.kt`, `core/LgIpk.kt`) vychází z projektu PlayCaption
  (https://github.com/AdamRuzick4/PlayCaption-app, AGPL-3.0: `LgInstalator.kt`, `LgDevUloziste.kt`,
  `LgDevMode.kt`, `webos/build.py`); hlavičky souborů to uvádějí.
- Spojení SSH/SFTP s televizí: knihovna JSch (https://github.com/mwiede/jsch, licence BSD).
- Xbox – přihlášení účtem Microsoft a spojení přes vzdálené hraní (`XboxAccount.kt`, `XboxLink.kt`,
  `core/Xbox.kt`) vychází z projektu PlayCaption (`XboxUcet.kt`, `XboxSpojeni.kt`, AGPL-3.0), který
  postup převzal z projektů **xbox-xcloud-player** (https://github.com/unknownskl/xbox-xcloud-player,
  unknownskl, MIT) a **XStreaming** (https://github.com/Geocld/XStreaming, Geocld, AGPL-3.0).
- Přenos obrazu z Xboxu: **WebRTC** (https://webrtc.org/), Android sestavení stream-webrtc-android
  (https://github.com/GetStream/webrtc-android, BSD/Apache 2.0).
- Aplikace pro televize Samsung (`tizen/app/platforma.js`, `core/SamsungWgt.kt`, průvodce
  `SamsungInstallActivity.kt`) vychází z přijímače PlayCaption pro Samsung (AGPL-3.0: `tizen/app/js/main.js`,
  `tizen/build.py`, `tizen/INSTALACE-Z-ANDROIDU.md`, `SamsungPruvodce.kt`).

Aplikace není produktem společnosti Sony Interactive Entertainment. „PlayStation“ a „PS5“ jsou jejich ochranné známky.
Aplikace není ani produktem společnosti Microsoft. „Xbox“ je ochranná známka společnosti Microsoft.
