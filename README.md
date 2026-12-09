# Raphael (v9.0)

Android (native Java) hafif AI sohbet kabuğu. Gemini (`gemini.google.com`), AI Studio (`aistudio.google.com`) ve DeepSeek (`chat.deepseek.com`) web arayüzlerini tek oturumlu arka plan WebView içinde çalıştırır.

## Ortam ve AI Geliştirme Kuralları
- Hedef: Samsung Galaxy A8 (Android 8 / minSdk 26, targetSdk 34, 3 GB RAM), sıfır harici kütüphane.
- Codespaces (Ubuntu): Geliştirici telefondan çalışır. MCP veya tek satırlı terminal ile çalışılır; büyük derleme/push çıktıları `rm -f kontrol.txt` sonrası `kontrol.txt` dosyasına yazılabilir.
- Tasarım: Mevcut sıcak tema (`14.5sp`) ve Web sekmesindeki Arka plan görüntü kapalı modu RAM tasarrufu için korunmalıdır.

## v9.0 Yenilikler
- Codespaces Yeniden Bağlanma Kesin Çözümü (`server/csctl.sh`, `server/install.sh`, `server/server.py`, `.devcontainer/devcontainer.json`, `CsManager.java`, `CsGhApi.java`): Boot sırasında `user-secrets-envs.json` / `merged_devcontainer.json` üzerinden `GITHUB_TOKEN` ve `CODESPACE_NAME` yükleme (`gh codespace ports visibility 7788:public` artık açılışta çalışır), `.start.lock` ile `docker-init.sh` / `postStartCommand` yarışını önleme, `setsid` `_portpub`, `60 sn` tünel beklemesi, `3x` `gist_sync.py` tekrarı, `/proc/<pid>/cmdline` PID doğrulaması, `install.sh` `root->user` `su` kancası, `postStartCommand` yaşam döngüsü düzeltmesi, `server.py` `def_cwd`/`get_cs` yedekleri ve `CsManager` içinde ölü `trycloudflare.com` URL kilidinin (`badCf`) kaldırılıp `app.github.dev` bağlantısında bayat tünelin ezilmemesi.
- Repo Silme (`CsMachinesUi.java`, `CsGhApi.deleteRepo`): Repolar listesinde uzun basma + repo adını elle yazarak çift onay + bağlı Codespace makinelerini önce silip ardından repoyu kalıcı silme.

## v8.0 Yenilikler
- DeepSeek Surucusu (`chat.deepseek.com`): Tek oturumlu WebView icinde DeepSeek destegi, DeepThink (Derin Dusunme) ac/kapa ve canli dusunme kutusu, Akilli Arama (Web aramasi) ac/kapa, web'den sohbet gecmisi alma (`listChats` / `readChat`) ve tekli/coklu dosya/gorsel yukleme.
- DeepSeek DOM, Coklu Tur & Markdown Uyumu (`deepseek.js`, `common.js`, `MdView.java`): `ds-button--disabled` dur/gonder algilama, `.ds-virtual-list` yerine `.ds-virtual-list-items` ile `inChat()` sinirlandirmasi + asama-asama gonderim (`click`/`PointerEvent`/`Enter`) sayesinde 2.+ mesaj & Codespaces takip gonderimi, `.md-code-block-banner` dil tespiti (AI Studio `mat-expansion-panel-header` korunarak) + cok satirli `<pre><span>` kod bloklari, `<u>` alti cizili + `***kalin+italik***` destegi, bosluk/checkbox duzenlemeleri ve `dsCount()` ile tekrarsiz coklu gorsel yukleme.

## v7.0 Yenilikler
- Repo & Codespace Yasam Dongusu: GitHub Hesaplari (PAT) ekranindan hesaba dokunarak veya CS penceresindeki Makineler | Repolar sekmesinden repolari listeleme, arama, 0'dan Private/Public repo olusturma ve mevcut/yeni repolardan Codespace olusturup baslatma.
- Tarayicisiz Oto-Kurulum (CsCrypto): Harici kutuphanesiz saf Java X25519 + Blake2b + XSalsa20-Poly1305 SealedBox ile RPH_CS_BOOT sirri ve per-Codespace SHA-256 token turetimi; .devcontainer/devcontainer.json ve server/install.sh ile tarayici acmadan otomatik sunucu kurulumu ve baglanti.
- Secimli Baslatma & Kapatma: Yeni veya sunucusuz mevcut Codespace seciminde "Server kurulup baslatilsin ve baglansin" vs "Sadece Codespaces aktiflestirilsin (sunucusuz)" sorusu, Dotfiles / tek satir kurulum kopyalama, Durdur (Stop) ve cift onayli kalici silme (Delete).

## v6.0 Yenilikler
- Codespaces Kontrol Merkezi: Coklu GitHub hesabi (PAT) ve makine profili yonetimi; /codespaces acilisinda canli durum taramasi, onayli API Start/Stop.
- Tarayicisiz Baglanti Koprusu: Microsoft devtunnel (kalici URL) + cloudflared (yedek) + gizli GitHub Gist (raphael-cs-tunnels) senkronizasyonu ve .devcontainer/devcontainer.json.

## v5.0 Yenilikler
- Raphael Code Dosya Alma & ZIP: @attach (dosya, gorsel veya 8 dosyaya kadar klasor yukleme) ve @zip (geri alma destekli paketleme).
- Raphael Codespaces MCP v2: ~/.raphael-cs/server.py uzerinden Code-benzeri yapisal dosya islemleri (@tree, @list, @read, @search, @mkdir, @write, @patch, @move, @delete, @zip, @undo), /workspaces/raphael-2 baslangicli tam erisim, @pull/@attach ile /sdcard/raphael/codespaces/ altina cekme-yukleme ve istege bagli sinirsiz otonom tur ayari.

## v4.0 Yenilikler
- Arka Plan Stabilitesi: Uzun yanit ve agentic dongulerin arka planda durmamasi icin BgWebView gorunurluk korumasi, RENDERER_PRIORITY_IMPORTANT, WifiLock, yenilenen WakeLock, moveTaskToBack ve document.hidden kilidi.
- Raphael Codespaces (MCP): Izole codespaces/ paketi ve assets/codespaces_mcp.md ile /codespaces komutu; uzak Ubuntu terminaline Bearer anahtarli asenkron job_id + yoklama koprusu.

## v3.0 Yenilikler
- **Raphael Code (2. Aşama):** `/sdcard/raphael/` içinde `CodeWorkspace`, `CodeProtocol` (`rph` komutları) ve `CodeUi` (`Raphael | Code` sekmeleri, `/code`, `/oku`, `/files`, `/undo`, `/chat`, `RAPHAEL.md`, Güvenli/Özgür mod, onay kartları, `.raphael_undo/`) ile AI Studio dosya/kod ajanı.
- **Arka Plan Servisi:** `AppCore` (`UiBridge`), `RaphaelService` (kalıcı bildirim + `Durdur`, `WakeLock`) ve `WebSession.detach()` ile arka planda kesintisiz çalışma ve dönüşte arayüz restorasyonu.
- **Bağlam Aktarımı & Web'den Sohbet Al:** Kaynak/model değişiminde geçmiş aktarımı ve Gemini sohbetlerini görselleriyle içe aktarma (`listChats`, `readChat`).
- **Sürücüler:** `gemini.js` çok satırlı `putText()`, `aistudio.js` `setSystemInstruction`, `common.js` arka plan `vis()` ve `rawTextLen()`.

## v2.0 Özellikler
- Gemini görseller: `inSkip()` ile `body.enable-mweb-header-mavatar` engeli aşıldı, `blob:` `<canvas>` yedeği ve Android 8 uyumlu AVIF-harici indirme eklendi.
- AI Studio düşünme: Süreç cevaba karışmaz; açılır/kapanır `▸ Düşünüyor…` / `▸ Düşünce` kutucuğunda tutulur.
- AI Studio token & Output: Üst çubukta toplam sohbet tokenı, gönderilen dosya yanında tokenı ve alt menüde `65K / 262K / 1M / Özel` Output ayarı (`maxOutputTokens`, varsayılan `65536`).
- Kod blokları & hız: Tamamlanan blok önbelleği + adaptif yoklama; `260dp` kaydırmalı kod penceresi; doğrudan `Download/` kaydı için `İndir` (otomatik dil uzantısı) ve `Kopyala`.
- HTML Preview koruması: AI Studio bitişte HTML bloğunu Preview moduna çevirse bile `WebSession` kodu kaybetmez, `aistudio.js` kod görünümüne çevirir ve `langOf()` `.title-text` okur.
- Tam ekran görselde ayrı `Kaydet` (doğrudan `Download/`, Android 8 izin uyumlu) ve `Paylaş`; dosya ön-yükleme (`invalidateUploads`, `uploadGen`, `topAtts()`).

## Kurulum ve Derleme (Codespaces)
- İlk kurulum ve derleme (JDK 17, Android SDK 34, Gradle 8.4): `bash build.sh` (çıktı: `Raphael.apk`). Sonraki: `./gradlew --no-daemon assembleDebug`.
- Temiz kaynak zip açıp sıfırdan derleme (`raphael-v3-kaynak.zip`): `cd "$(git rev-parse --show-toplevel)" && find . -mindepth 1 -maxdepth 1 ! -name .git ! -name raphael-v3-kaynak.zip -exec rm -rf {} + && unzip -oq raphael-v3-kaynak.zip && rm -f raphael-v3-kaynak.zip && bash build.sh`
- AI sohbetine `.js/.xml/.sh` dahil tek `.txt` almak için: `{ for f in build.sh build.gradle settings.gradle gradle.properties app/build.gradle app/src/main/AndroidManifest.xml app/src/main/res/values/styles.xml app/src/main/assets/js/*.js app/src/main/java/com/raphael/app/*.java app/src/main/java/com/raphael/app/*/*.java; do echo "=== $f ==="; cat "$f"; done; } > tum_kod.txt`

## Dosya Haritası
- `server/`: Uzak Codespaces sunucusu (`server.py`, `csctl.sh`, `gist_sync.py`, `install.sh`, `README.md`).
- `codespaces/`: `CsConfig`, `CsProfiles`, `CsCrypto`, `CsClient`, `CsGhApi`, `CsManager`, `CsProtocol`, `CsUi`, `CsMachinesUi` (coklu PAT, repo/codespace olusturma, SealedBox oto-kurulum, canli VM kontrolu, Gist tunel, MCP).
- `MainActivity.java`: `AppCore.UiBridge` arayüzü, sohbet/web/Code ekranları, arka plan akış restorasyonu, web'den sohbet alma, doğrudan `Download/` kayıt.
- `core/AppCore.java` & `RaphaelService.java`: Tekil oturum/durum yöneticisi, `WakeLock` ve kalıcı foreground bildirim servisi.
- `code/CodeProtocol.java`, `CodeWorkspace.java`, `CodeUi.java`: `rph` ayrıştırıcı, `/sdcard/raphael/` sandbox dosya/yama/geri alma motoru ve Code bileşenleri.
- `FileProv.java`: `imgs/`, `export/`, `up/` ContentProvider (`com.raphael.app.files`).
- `core/Site.java` & `WebSession.java`: Tekil WebView, `attach`/`detach`, `setSystemInstruction`, `fetchImages`, adaptif takip.
- `ui/MdView.java` & `Ui.java`: Dahili Markdown çizici (`260dp` kod kutusu + `İndir`/`Kopyala`), sıcak tema.
- `data/Chat.java`, `Msg.java`, `ChatStore.java`: Sohbet JSON geçmişi (`codeDir`/`codeAuto` dahil) ve görseller.
- `assets/js/common.js`, `gemini.js`, `aistudio.js`, `deepseek.js`: DOM->Markdown, `putText`, `listChats`/`readChat`, `setSystemInstruction`, DeepSeek DeepThink/Web Arama, `vis()`.
- `AndroidManifest.xml`, `res/`, `build.sh`: Foreground/depolama izinleri, `RaphaelService`, ikonlar ve derleme betiği.

## Yol Haritası
- 1. Aşama devamı: `ChatGPT` sürücüsü (DeepSeek v8.0 ile tamamlandı).
- 2. Aşama: Tamamlandı (Raphael Code yerel çalışma alanı ve geri alma).
- 3. Aşama: Çoklu model ajan orkestrasyonu.
