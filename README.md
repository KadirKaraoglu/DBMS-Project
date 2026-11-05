# Airline Reservation System

DBMS dersi ekip projesi: Spring Boot + MySQL REST API ve ayrı çalışan HTML/CSS/JS frontend.

| Klasör | İçerik |
|---|---|
| `backend/` | Spring Boot API, Flyway migration'ları |
| `frontend/` | HTML/CSS/JS arayüzü |
| `compose.yaml` | Yerel MySQL ve API konteynerleri |

Herkes projeyi kendi bilgisayarında çalıştırır ve kendi yerel veritabanını kullanır. Tablolar Flyway ile herkeste aynı kurulur.

## Kurulum

Gerekenler: Git ve Docker Desktop. Backend geliştirenler için ayrıca JDK 21 veya üstü.

```
git clone https://github.com/KadirKaraoglu/DBMS-Project.git
cd DBMS-Project
```

### Frontend geliştiriyorsan

Java kurman gerekmez, API de Docker'da çalışır:

```
docker compose --profile api up -d --build
```

- API: http://localhost:8080
- Swagger (endpoint listesi): http://localhost:8080/swagger-ui.html

`git pull` sonrası aynı komutu tekrar çalıştır, API güncellenir. Durdurmak için `docker compose --profile api down`.

Sayfaları `http://localhost:5500` adresinden aç. Live Server `127.0.0.1:5500` açarsa tarayıcı adresini `localhost` yap; yoksa istekler CORS hatası alır.

### Backend geliştiriyorsan

MySQL Docker'da, API senin bilgisayarında çalışır:

```
docker compose up -d
cd backend
```

`src/main/resources/application-local.properties.example` dosyasını aynı klasöre `application-local.properties` adıyla kopyala. Sonra:

```
.\mvnw.cmd spring-boot:run      # Windows
./mvnw spring-boot:run          # macOS / Linux
```

Testler (`mvnw test`) de çalışan MySQL'e bağlanır, önce `docker compose up -d` gerekir.

Eclipse için: **Import > Existing Maven Projects** ile `backend/` klasörünü seç.

## Veritabanı

- MySQL bilgisayarda `localhost:3307` üzerinden erişilebilir (`root` / `root`, yalnızca yerel geliştirme için).
- Veritabanını sıfırlamak için `docker compose --profile api down -v`. Sonraki açılışta Flyway tabloları baştan kurar.
- Birleştirilmiş bir migration dosyası değiştirilmez, değişiklik yeni dosyayla yapılır (`V2__...`, `V3__...`). İki kişi aynı numarayı alırsa, sonra birleştiren kendi numarasını yükseltir.

## Git

`main` korumalıdır, doğrudan push yapılmaz. Her iş için `main`'den kısa ömürlü bir branch açılır (ör. `feature/12-ucus-arama`). İş bitince Pull Request açılır; testler geçip bir kişi onaylayınca birleştirilir.
