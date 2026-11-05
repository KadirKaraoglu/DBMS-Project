# Airline Reservation System

DBMS dersi ekip projesi: Spring Boot + MySQL REST API ve ayrı çalışan HTML/CSS/JS frontend.

Herkes projeyi kendi bilgisayarında çalıştırır ve kendi yerel veritabanını kullanır. Kod GitHub'dan, tablolar Flyway migration'larından gelir. Bu yüzden herkeste aynı ortam kurulur, ama veri paylaşılmaz: senin eklediğin kayıt arkadaşında görünmez.

- **Frontend geliştiriyorsan:** 1, 2, 3 ve 4. bölümler
- **Backend geliştiriyorsan:** 1, 2, 3 ve 5. bölümler
- **Herkes için:** bir hata alırsan 6. bölüm, kod yazmaya başlamadan önce 8. bölüm

## 1. Gerekenler

| Program | Frontend | Backend |
|---|---|---|
| [Git](https://git-scm.com/downloads) | Gerekli | Gerekli |
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | Gerekli | Gerekli |
| [VS Code](https://code.visualstudio.com/) ve Live Server eklentisi | Gerekli | - |
| JDK 21 veya üstü | - | Gerekli |
| Eclipse veya başka bir Java IDE'si | - | Gerekli |

Repo özeldir. Önce GitHub'a giriş yapıp https://github.com/KadirKaraoglu/DBMS-Project/invitations adresinden daveti kabul et.

## 2. Komutlar nerede çalıştırılır

Komutların hepsi **PowerShell**'de çalışır (Başlat menüsüne "PowerShell" yaz). Önemli olan hangi klasörde çalıştırıldıklarıdır:

```
C:\repos\DBMS-Project\                  ← docker compose komutları burada
├─ compose.yaml
├─ README.md
├─ frontend\                            ← VS Code'da bu klasör açılır
└─ backend\                             ← Copy-Item ve mvnw komutları burada
   ├─ mvnw.cmd
   ├─ pom.xml
   └─ src\main\resources\
      ├─ application.properties
      ├─ application-local.properties.example
      └─ application-local.properties   ← 5.2'de oluşur, git'e girmez
```

PowerShell satırın başında hangi klasörde olduğunu gösterir, örneğin `PS C:\repos\DBMS-Project>`. Komuttan önce oraya bak.

Mac veya Linux kullanıyorsan klasör yolu farklı olur (ör. `~/repos`), `Copy-Item` yerine `cp`, `.\mvnw.cmd` yerine `./mvnw` kullanılır.

## 3. Projeyi indir (herkes)

Docker Desktop'ı aç, sol altta motorun çalıştığını gösterene kadar bekle. Sonra PowerShell'de sırayla çalıştır:

```powershell
mkdir C:\repos
cd C:\repos
git clone https://github.com/KadirKaraoglu/DBMS-Project.git
cd DBMS-Project
```

- `mkdir` klasör zaten varsa hata verir, önemli değil, devam et.
- `git clone`, `C:\repos\DBMS-Project` klasörünü kendisi oluşturur.
- İlk seferde tarayıcıda GitHub girişi ister. Davet edilen hesapla gir.
- Tedbir olarak OneDrive ile eşitlenen klasörlerden (Masaüstü çoğu zaman öyledir) ve yolunda boşluk ya da Türkçe karakter olan klasörlerden kaçın.

Satır başı artık `PS C:\repos\DBMS-Project>` olmalı.

## 4. Frontend geliştiriyorsan

Java kurman gerekmez: MySQL de API de Docker'da çalışır. Sen yalnızca VS Code'da `frontend` klasöründe çalışırsın.

### 4.1 MySQL ve API'yi başlat

`C:\repos\DBMS-Project` klasöründe:

```powershell
docker compose --profile api up -d --build
```

İlk çalıştırma imajları indirip API'yi derlediği için uzun sürebilir, sonrakiler daha hızlıdır. Komut bitince pencereyi kapatabilirsin, konteynerler arka planda çalışmaya devam eder.

### 4.2 Çalıştığını kontrol et

```powershell
docker ps
```

`airline-api` ve `airline-mysql` satırlarında `(healthy)` görünmeli. Bu birkaç saniye sürebilir, `(health: starting)` görüyorsan biraz bekleyip tekrar çalıştır.

Tarayıcıda şunları aç:

- http://localhost:8080/actuator/health adresinde `"status":"UP"` yazmalı.
- http://localhost:8080/swagger-ui.html adresi API'nin endpoint listesini gösterir. Liste backend tarafı endpoint ekledikçe dolar.

### 4.3 VS Code ve Live Server'ı ayarla

Bu adım bir kez yapılır, **atlama**: Live Server varsayılan olarak `127.0.0.1:5500` adresini açar, API ise yalnızca `localhost:5500` adresinden gelen istekleri kabul eder. Tarayıcı bu ikisini farklı adres sayar, ayar yapılmazsa bütün istekler CORS hatası alır.

1. VS Code'da Extensions (`Ctrl+Shift+X`) bölümünden **Live Server** (Ritwick Dey) eklentisini kur.
2. **File > Open Folder** ile `C:\repos\DBMS-Project\frontend` klasörünü aç.
3. Settings'i aç (`Ctrl+,`), arama kutusuna `liveServer.settings.host` yaz, değeri `localhost` yap.

### 4.4 Sayfaları aç

Bir HTML dosyasına sağ tıklayıp **Open with Live Server** seç ya da alttaki durum çubuğunda **Go Live**'a bas. `frontend` klasörü henüz boş olduğu için ilk HTML dosyası eklenince bu adım çalışır.

Tarayıcının adres çubuğu `http://localhost:5500/...` ile başlamalı. Dosyayı kaydedince sayfa kendiliğinden yenilenir.

### 4.5 API'ye istek at

API adresi `http://localhost:8080`. Bağlantıyı denemek için Live Server'ın açtığı sayfada `F12` ile Console'u açıp şunu çalıştır:

```js
fetch("http://localhost:8080/actuator/health").then(r => r.json()).then(console.log);
```

Çıktıda `status: "UP"` görünmeli. Hangi endpoint'in hangi JSON'u beklediği ve döndürdüğü Swagger'da yazar. Henüz hazır olmayan bir endpoint için önce backend'ci ile JSON biçiminde anlaşıp sayfayı sahte veriyle geliştirebilirsin.

### 4.6 Günlük kullanım

| Ne zaman | Komut (`C:\repos\DBMS-Project` klasöründe) |
|---|---|
| Sabah başlarken (önce Docker Desktop'ı aç) | `docker compose --profile api up -d` |
| `git pull` sonrası, API'yi güncellemek için | `docker compose --profile api up -d --build` |
| İşin bitince (veri silinmez) | `docker compose --profile api down` |
| API hata veriyorsa loglarını görmek için | `docker logs airline-api` |

## 5. Backend geliştiriyorsan

MySQL Docker'da, API senin bilgisayarında çalışır.

### 5.1 MySQL'i başlat

`C:\repos\DBMS-Project` klasöründe:

```powershell
docker compose up -d
```

Sonra `docker ps` çalıştır. `airline-mysql` satırında `(healthy)` görünmeli, bu yaklaşık 30 saniye sürebilir.

### 5.2 Ayar dosyanı oluştur

Bu adım bir kez yapılır:

```powershell
cd backend
Copy-Item src\main\resources\application-local.properties.example src\main\resources\application-local.properties
```

Satır başı `PS C:\repos\DBMS-Project\backend>` olmalı. Komut başarılıysa hiçbir şey yazmaz.

`application.properties` GitHub'dan gelir. `.gitignore`'da olan yalnızca içine secret yazılan `application-local.properties` dosyasıdır, bu yüzden herkes kendi kopyasını oluşturur.

### 5.3 API'yi çalıştır

`backend` klasöründe:

```powershell
.\mvnw.cmd spring-boot:run
```

- İlk çalıştırma Maven'ı ve kütüphaneleri indirdiği için uzun sürebilir.
- Tablolar ilk açılışta Flyway ile kendiliğinden kurulur.
- Logda `Started AirlineReservationSystemApplication` görününce hazırdır.
- http://localhost:8080/actuator/health adresinde `"status":"UP"` yazmalı.
- API çalıştığı sürece pencere meşgul kalır, kapatma. Durdurmak için `Ctrl+C`, başka komutlar için yeni bir PowerShell aç.

### 5.4 IDE'de aç

Eclipse'te **File > Import > Maven > Existing Maven Projects** ile `C:\repos\DBMS-Project\backend` klasörünü seç.

### 5.5 Testleri çalıştır

`backend` klasöründe (testler de çalışan MySQL'e bağlanır, önce 5.1 gerekir):

```powershell
.\mvnw.cmd test
```

### 5.6 Günlük kullanım

| Ne zaman | Komut | Klasör |
|---|---|---|
| Sabah başlarken (önce Docker Desktop'ı aç) | `docker compose up -d` | `C:\repos\DBMS-Project` |
| API'yi çalıştırmak için | `.\mvnw.cmd spring-boot:run` | `C:\repos\DBMS-Project\backend` |
| İşin bitince (veri silinmez) | `docker compose down` | `C:\repos\DBMS-Project` |

## 6. Sık karşılaşılan hatalar

| Hata | Neden | Çözüm |
|---|---|---|
| `Repository not found` | Davet kabul edilmemiş ya da başka hesapla girilmiş | 1. bölümdeki daveti kabul et, doğru hesapla gir |
| `no configuration file provided` | Yanlış klasördesin | `cd C:\repos\DBMS-Project` |
| `error during connect` ve `dockerDesktopLinuxEngine` | Docker Desktop kapalı | Docker Desktop'ı aç, hazır olunca tekrar dene |
| `port is already allocated` | 8080 veya 3307 portunu başka bir program kullanıyor | O programı kapat. `docker ps` ile başka konteyner açık mı bak |
| Tarayıcı Console'da `CORS` hatası | Sayfa `localhost:5500` dışında bir adresten açık | 4.3'ü yap. Adres başka bir port gösteriyorsa 5500'ü kullanan diğer Live Server'ı kapat |
| Tarayıcıda `ERR_CONNECTION_REFUSED` | API çalışmıyor | `docker ps` ile bak, gerekirse `docker logs airline-api` |
| `Access denied for user '<kullanıcı adın>'` | Ayar dosyası yok | 5.2'yi yap |
| `Port 8080 was already in use` | API zaten Docker'da açık | `docker compose --profile api down`, sonra `docker compose up -d` |
| Flyway `Validate failed` | Yerel veritabanın, bulunduğun daldaki migration'larla uyuşmuyor | 7. bölümdeki gibi veritabanını sıfırla |

Sayfanı `127.0.0.1` veya başka bir porttan açman gerekiyorsa API'ye bunu söyleyebilirsin. Ayar yalnızca o PowerShell penceresinde geçerlidir:

```powershell
$env:APP_FRONTEND_URL = "http://127.0.0.1:5500"
docker compose --profile api up -d
```

## 7. Veritabanı

- Bilgisayardan erişim: `localhost:3307`, kullanıcı `root`, şifre `root`, veritabanı `airline_db`. MySQL Workbench gibi bir programla bağlanabilirsin. Şifre yalnızca yerel geliştirme içindir, port dışarıya kapalıdır.
- Komut satırından erişim: `docker exec -it airline-mysql mysql -uroot -proot airline_db`
- **Sıfırlama:** `docker compose --profile api down -v` yerel veritabanındaki **bütün veriyi siler**. Sonraki açılışta Flyway tabloları baştan kurar.
- Herkesin aynı test verisini görmesi için veri elle eklenmez, migration dosyasına yazılır (`V2__seed_data.sql` gibi).

**Migration kuralları:**

- Şema `backend/src/main/resources/db/migration` altındadır.
- `main`'e girmiş bir migration dosyası **asla değiştirilmez**. Değişiklik yeni dosyayla yapılır (`V2__...`, `V3__...`).
- İki kişi aynı numarayı alırsa, sonra birleştiren kendi numarasını yükseltir.

## 8. Git ile çalışma

Kişi başına değil, **iş başına** kısa ömürlü bir dal açılır ve birkaç gün içinde `main`'e birleştirilir. GitHub bunu zorlamıyor, düzen ekibe bağlı: `main`'e doğrudan push yapma.

Dal adı örnekleri: `feature/12-ucus-arama`, `fix/koltuk-secimi`, `docs/kurulum`. Küçük harf kullan, Türkçe karakter kullanma.

### Adım adım

```powershell
# 1. main'in en güncel halinden dal aç
git switch main
git pull
git switch -c feature/ucus-arama

# 2. Kodu yaz, sonra neyin değiştiğine bak
git status

# 3. Değişen dosyaları adıyla ekleyip commit at
git add backend/src/main/java/com/dbmsproject/airline_reservation_system/...
git commit -m "Uçuş arama endpoint'i eklendi"

# 4. GitHub'a gönder
git push -u origin feature/ucus-arama
```

Sonra GitHub'da repoya gir, çıkan **Compare & pull request** düğmesine bas ve Pull Request (PR) aç. Açıklamaya ne değiştiğini ve nasıl denediğini yaz.

### Birleştirmeden önce

1. **Testler:** PR'da `backend` kontrolü otomatik çalışır. Kırmızıysa **Details** ile hatayı gör, düzeltip aynı dala tekrar push et. GitHub kırmızı PR'ı engellemez, kontrol sende.
2. **Çakışma:** GitHub çakışma gösterirse `git merge origin/main` ile `main`'i dalına al ve çöz.

Bunlar tamamsa PR'ı kendin birleştirebilirsin, onay zorunlu değil. Başkasının işini etkileyen veya emin olmadığın bir değişiklikte birleştirmeden önce bir arkadaşından bakmasını iste.

Birleşince dal GitHub'dan otomatik silinir. Yeni işe yine ilk adımdan başla.

### Dikkat edilecekler

- Sık sık `git status` ve `git diff` ile bak, commit'e ne girdiğini bil.
- `git push --force` kullanma, başkasının dalına commit atma.
- `.env`, `application-local.properties`, parola veya API anahtarı commit etme.

## 9. Secret'lar

JWT, Stripe ve mail ayarları gibi secret'lar `application-local.properties` dosyasına yazılır, GitHub'a girmez.

- Yeni bir ayar eklendiğinde adı `application-local.properties.example` dosyasına değersiz olarak eklenir, böylece herkes neyin gerektiğini görür.
- Herkes mümkünse kendi test anahtarını alır. Ortak bir değer gerekiyorsa grup sohbetine yazılmaz, özelden paylaşılır.
- Bir secret yanlışlıkla commit edilirse silmek yetmez, geçmişte kalır. Hemen ekibe söyle ve o anahtarı değiştir.
