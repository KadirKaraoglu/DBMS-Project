# İş Planı

Bu belge projede yapılacak işleri yapılma sırasına göre listeler. **Kişi ataması yoktur:** ekip işleri konuşur ve özet tablodaki Sorumlu sütununu doldurur.

Büyüklükler (Küçük, Orta, Büyük) kaba bir tahmindir, yalnızca işleri dengeli paylaşmak içindir.

## Puan nereden geliyor

Kaynak: COSC 3318 rubriği. Uygulama kodu tek başına notun %15'idir.

| Grup | Kalemler | Puan |
|---|---|---|
| Tasarım ve rapor | Introduction 5, User Requirements 5, ERD 20, Relational Schemas 20, Future Work 2, Conclusion 2, Work Distribution 1 | %55 |
| SQL | SQL Implementation 15, SQL Test 5 | %20 |
| Uygulama, test, güvenlik | Application Implementation 15, Application Tests 5, Security Evaluation 5 | %25 |

Hoca iki şeyi özellikle belirtiyor: gereksinimler veya ERD basitse, tasarım onlara tam uysa bile not yüksek olmaz. Tam puan için de uygulamanın yazılan gereksinimleri tamamen karşılaması gerekir. Bu yüzden R2'de listelenen her özellik yapılmalıdır.

## Genel sıra

1. **Hemen başlayabilenler:** T1, T2, T5, T6, S1, R1, R3, R4. Bunlar başka bir işi beklemez.
2. **Entity'ler bitince:** Ö1 ve Ö2, ardından Ö3 ve Ö4. Diğer özelliklerin çoğu bunlara bağlıdır.
3. **Paralel gidenler:** Ö5-Ö12. Her biri, bağlı olduğu iş birleşince başlayabilir.
4. **Ana akış çalışınca:** S2, S3, Y1, Y2.
5. **En son:** R5, R6.

## Özet

| Kod | İş | Büyüklük | Önce bitmesi gereken | Rubrik | Sorumlu |
|---|---|---|---|---|---|
| T1 | Uçuş entity'leri (8 tablo) | Büyük | - | Application | |
| T2 | Kullanıcı entity'leri (3 tablo) | Küçük | - | Application | |
| T3 | Personel entity'leri (5 tablo) | Orta | T1 | Application | |
| T4 | Rezervasyon entity'leri (9 tablo) | Büyük | T1, T2 | Application | |
| T5 | Ortak API yapısı | Küçük | - | Application | |
| T6 | Frontend iskeleti | Orta | - | Application | |
| Ö1 | Kayıt, giriş ve yetki | Büyük | T2, T5 | Application, Security | |
| Ö2 | Uçuş arama | Orta | T1, T5 | Application | |
| Ö3 | Rezervasyon oluşturma | Büyük | Ö1, Ö2, T4 | Application | |
| Ö4 | Ödeme | Büyük | Ö3 | Application | |
| Ö5 | E-posta bildirimleri | Orta | Ö4 | Application | |
| Ö6 | Rezervasyonlarım ve iptal | Orta | Ö3 | Application | |
| Ö7 | Check-in ve koltuk seçimi | Büyük | Ö3 | Application | |
| Ö8 | Ek hizmet ve bagaj | Orta | Ö3 | Application | |
| Ö9 | Admin: uçuş yönetimi | Büyük | Ö1 | Application | |
| Ö10 | Google ile giriş | Küçük | Ö1 | Application | |
| Ö11 | Sadakat hesabı | Orta | Ö1, Ö4 | Application | |
| Ö12 | Admin: personel | Orta | T3, Ö9 | Application | |
| S1 | Test verisi (`V2__seed_data.sql`) | Orta | - | SQL Test | |
| S2 | İş senaryosu sorguları | Orta | S1 | SQL Test | |
| S3 | Veritabanı diyagramı ve ERD karşılaştırması | Küçük | Açık soru 1 | SQL Implementation | |
| Y1 | Uygulama testleri ve ekran görüntüleri | Orta | Ö1-Ö6 | Application Tests | |
| Y2 | Güvenlik değerlendirmesi | Orta | Ö1 | Security Evaluation | |
| R1 | Introduction | Küçük | - | Introduction | |
| R2 | User Requirements | Orta | Özellik listesinin kesinleşmesi | User Requirements | |
| R3 | ERD ve tasarım gerekçeleri | Orta | Açık soru 1 | ERD | |
| R4 | Relational Schemas | Büyük | - | Relational Schemas | |
| R5 | Future Work ve Conclusion | Küçük | Diğer işler | Future Work, Conclusion | |
| R6 | Work Distribution | Küçük | Diğer işler | Work Distribution | |

## Temel işler

Özellikler bunların üzerine kurulur. Entity'ler `V1__create_tables.sql` ile birebir uyumlu olmalıdır: uygulama `ddl-auto=validate` ile açılır ve uyumsuzlukta hata verir. Birleşik anahtarlar için `@EmbeddedId` ve `@MapsId`, ISA için `@Inheritance(strategy = JOINED)` kullanılır.

**T1. Uçuş entity'leri.** `airport`, `route`, `aircraft_type`, `aircraft`, `cabin_class`, `seat`, `flight`, `flight_cabin_fare`. Birleşik anahtarların çoğu buradadır: `flight (flight_no, dep_date)`, `seat (type_code, row_no, col_letter)`. Örnek kalıp burada oluşacağı için diğer entity'ler de buna bakar.

**T2. Kullanıcı entity'leri.** `passenger`, `user_account`, `loyalty_account`. `user_account` ve `loyalty_account` arasında ISA vardır. Google kullanıcılarında `password_hash` boştur.

**T3. Personel entity'leri.** `crew_member`, `pilot`, `cabin_crew`, `pilot_qualification`, `flight_crew_assignment`. `crew_member`'dan `pilot` ve `cabin_crew`'a ISA vardır. Kolon adı `rank` değil `pilot_rank`'tir.

**T4. Rezervasyon entity'leri.** `reservation`, `reservation_flight`, `passenger_reservation`, `ticket`, `extra_service`, `ticket_extra_service`, `baggage`, `payment`, `email_notification`. En çok bağlantı burada: `ticket` hem yolcu rezervasyonuna hem rezervasyon uçuşuna hem koltuğa bağlıdır.

**T5. Ortak API yapısı.** Paket düzeni (`controller`, `service`, `repository`, `dto`, `entity`), tüm endpoint'ler için tek tip hata cevabı ve doğrulama hatalarının nasıl döneceği. Herkes aynı biçimi kullansın diye özelliklerden önce yapılır.

**T6. Frontend iskeleti.** `frontend/` klasör düzeni, ortak stil, menü, API adresini ve JWT'yi tek yerden yöneten yardımcı dosya. Özellik endpoint'leri hazır olana kadar sayfalar sahte veriyle geliştirilebilir. JSON biçimi önce backend ile konuşulur.

## Özellikler

Bir özelliğin controller, servis, repository, DTO ve testleri birlikte yazılır, ilgili sayfa da aynı özelliğin parçasıdır.

### Ana akış (demo bunsuz olmaz)

**Ö1. Kayıt, giriş ve yetki.** E-posta ve şifreyle kayıt ve giriş. Şifre BCrypt ile saklanır, girişte JWT döner. Her istekte token doğrulanır. Şu anki geçici "tüm istekler serbest" ayarı burada gerçek kurallarla değiştirilir: herkese açık yollar, müşteri yolları, yalnızca admin yolları. Kullanıcı yolcu kaydına da bağlanır.
- Tablolar: `user_account`, `passenger`
- Sayfalar: kayıt, giriş

**Ö2. Uçuş arama.** Kalkış, varış ve tarihe göre uçuş listesi, kabin sınıfı fiyatları, gidiş-dönüş için iki yön. İptal edilmiş uçuşlar listelenmez.
- Tablolar: `airport`, `route`, `flight`, `flight_cabin_fare`, `cabin_class`
- Sayfalar: arama formu, sonuç listesi

**Ö3. Rezervasyon oluşturma.** Seçilen uçuşlar ve yolcularla `PENDING` durumunda rezervasyon. 6 karakterlik PNR ve bilet numaraları üretilir, kabin fiyatı bilete yazılır.
- Kurallar: rezervasyon başına en fazla 9 yolcu servis katmanında kontrol edilir. Şema aynı yolcuya aynı uçuşta ikinci bileti engellemez, bunu da servis kontrol eder.
- Tablolar: `reservation`, `reservation_flight`, `passenger`, `passenger_reservation`, `ticket`
- Sayfalar: yolcu bilgileri, rezervasyon özeti
- Dikkat: bkz. açık soru 2

**Ö4. Ödeme.** Stripe test moduyla ödeme başlatma, webhook ile sonucu alma. Başarılı ödemede rezervasyon `CONFIRMED` olur, iptalde iade yapılır. Webhook gerçekten Stripe'tan mı geliyor diye imzası doğrulanır. Geliştirmede webhook için Stripe CLI kullanılır.
- Tablolar: `payment`, `reservation`
- Sayfalar: ödeme, sonuç

**Ö5. E-posta bildirimleri.** Rezervasyon ve ödeme için Gmail SMTP ile mail. Her gönderim `QUEUED`, `SENT` veya `FAILED` durumuyla kaydedilir. Mail gönderilemezse rezervasyon bozulmamalıdır.
- Tablolar: `email_notification`
- Sayfa yok

**Ö6. Rezervasyonlarım ve iptal.** Kullanıcının rezervasyon listesi, PNR ile detay, iptal. Kullanıcı yalnızca kendi rezervasyonunu görebilmelidir.
- Dikkat: `uk_ticket_seat` iptal edilmiş biletleri de sayar. İptal edilen biletin koltuk alanları boşaltılmazsa o koltuk bir daha satılamaz.
- Tablolar: `reservation`, `ticket`
- Sayfalar: rezervasyon listesi, detay

### Ek özellikler (şemada var, ana akıştan sonra)

**Ö7. Check-in ve koltuk seçimi.** Uçuşun koltuk haritası ve dolu koltuklar, koltuk seçimi, check-in zamanı ve `CHECKED_IN` durumu. İki kişi aynı anda aynı koltuğu seçerse biri düzgün bir hata almalıdır.
- Dikkat: şema, koltuğun o uçuşun uçak tipine ait olduğunu zorlamaz, bunu servis kontrol eder. Bkz. açık soru 2.
- Tablolar: `seat`, `ticket`
- Sayfalar: koltuk haritası, check-in

**Ö8. Ek hizmet ve bagaj.** Hizmet listesi, bilete adetli hizmet ekleme ve o anki fiyatı kaydetme, bilete bagaj ekleme.
- Tablolar: `extra_service`, `ticket_extra_service`, `baggage`
- Sayfalar: rezervasyon detayına ekleme bölümleri

**Ö9. Admin: uçuş yönetimi.** Havaalanı, rota, uçak tipi, uçak, kabin, koltuk, uçuş ve fiyat ekleme ve düzenleme, uçuş durumu güncelleme. Yalnızca admin erişir. Küçük ama çok sayıda ekran ve endpoint olduğu için toplam iş büyüktür.
- Tablolar: `airport`, `route`, `aircraft_type`, `aircraft`, `cabin_class`, `seat`, `flight`, `flight_cabin_fare`
- Sayfalar: admin ekranları; zaman kalmazsa demoda Swagger'dan gösterilebilir

**Ö10. Google ile giriş.** Frontend Google Identity Services ile ID token alır, backend `google-api-client` ile doğrular ve kendi JWT'sini döner. Hesap yoksa `password_hash` boş olarak oluşturulur.
- Tablolar: `user_account`
- Sayfalar: giriş sayfasına Google düğmesi

**Ö11. Sadakat hesabı.** Üyelik, tamamlanan uçuşlardan `route.distance_miles` üzerinden mil kazanma, mil bakiyesi ve seviye (`BASIC`, `SILVER`, `GOLD`, `PLATINUM`). Seviye eşiklerine ekipçe karar verilmelidir.
- Tablolar: `loyalty_account`
- Sayfalar: hesabım

**Ö12. Admin: personel.** Pilot ve kabin ekibi kaydı, pilotun uçurabildiği uçak tipleri, uçuşa ekip atama. Pilot yalnızca yetkili olduğu uçak tipine atanabilmelidir.
- Tablolar: `crew_member`, `pilot`, `cabin_crew`, `pilot_qualification`, `flight_crew_assignment`
- Sayfalar: admin ekranları

## SQL işleri

**S1. Test verisi.** `backend/src/main/resources/db/migration/V2__seed_data.sql`: tüm tablolar için gerçekçi veri (havaalanları, rotalar, uçuşlar, koltuklar, kullanıcılar, rezervasyonlar). Herkes aynı veriyi görür, frontend de bununla çalışır. Entity beklemez, yalnızca V1'e bağlıdır. Durum değerleri değişirse etkilenir, bkz. açık soru 3.

**S2. İş senaryosu sorguları.** SQL Test kalemi: önemli iş kurallarını doğrulayan insert ve sorgular. Örnekler: bir uçuştaki boş koltuklar, 10. yolcunun neden reddedildiği, aynı koltuğa ikinci biletin hata vermesi, kabin bazında gelir. Her senaryo, hangi kuralı doğruladığı ve çıktısıyla rapora girer.

**S3. Veritabanı diyagramı.** SQL Implementation kalemi: MySQL Workbench ile `localhost:3307` üzerinden diyagram üretilir ve ERD ile şemayla karşılaştırılır. Farklar belgelenir. Bilinen farklar: `Issued for` (açık soru 1) ve `rank` yerine `pilot_rank` (`rank` MySQL'de ayrılmış kelimedir).

## Test ve güvenlik

**Y1. Uygulama testleri.** Application Tests kalemi: gerçek senaryolar baştan sona denenir ve ekran görüntüsü alınır. Örnek akış: kayıt, arama, rezervasyon, ödeme, mail, iptal. Hatalı durumlar da gösterilir: 10 yolcu, dolu koltuk, başarısız ödeme.

**Y2. Güvenlik değerlendirmesi.** Security Evaluation kalemi. Tam puan için dört başlık isteniyor:
- **SQL injection:** arama ve giriş alanlarına `' OR 1=1 --` gibi girdiler denenir.
- **Authentication:** token'sız, süresi dolmuş ve değiştirilmiş token ile istekler reddedilmelidir.
- **Authorization:** müşteri admin yoluna, kullanıcı başkasının rezervasyonuna erişememelidir.
- **Şifreleme:** şifrelerin veritabanında BCrypt ile durduğu gösterilir. Demo yalnızca localhost'ta olduğu için HTTPS yoktur, bu sınır R5'te belirtilir.

## Rapor

**R1. Introduction.** Problem, neden önemli olduğu, çözümün amacı ve etkisi.

**R2. User Requirements.** Her özellik için gereksinim ve use case. Özellik listesi kesinleşince yazılır. Yapılmayacak bir özellik yazılmaz.

**R3. ERD ve tasarım gerekçeleri.** ERD ve neden böyle tasarlandığı: weak entity'ler, ISA, M:N ilişkiler. Tam puan için gerekçeler de isteniyor. ERD dosyası repoya eklenmeli.

**R4. Relational Schemas.** ERD'den tablolara eşleme ve özel durumların açıklaması: birleşik anahtarlar, ISA tabloları, M:N tabloları, CHECK kısıtları, boş bırakılabilen alanlar, 9 yolcu kuralının neden serviste olduğu.

**R5. Future Work ve Conclusion.** Somut geliştirme önerileri, özetle ne yapıldığı ve öğrenilenler.

**R6. Work Distribution.** Herkesin rolü ve katkısı. Bu belgedeki Sorumlu sütunu ve GitHub geçmişi kaynak olarak kullanılır.

## Ekipçe karar verilecekler

1. **`Issued for` oku:** ERD'de `Ticket - PassengerReservation` 1:1, şemada 1:N, çünkü gidiş-dönüşte yolcu başına birden fazla bilet gerekir. SQL Implementation'da tam puan için tam uyum isteniyor. Öneri: yalnızca bu ok düzeltilir, birleşik anahtarlara dokunulmaz. Düzeltilmezse fark gerekçesiyle rapora yazılır.
2. **Bilet hangi kabin için alındı?** `ticket` tablosunda kabin bilgisi yok ve koltuk boş olabiliyor. Koltuk check-in'e bırakılırsa, ekonomi bileti alan yolcunun business koltuk seçmesi şemadan engellenemez ve bir kabinde kaç bilet satıldığı da bilinemez. İki seçenek var: koltuk rezervasyon sırasında seçilir (şema değişmez, önerilen) ya da yeni bir migration ile bilete `cabin_code` eklenir (ERD de değişir).
3. **Durum değerleri:** Şemadakiler ekipçe onaylanmadı. Değişirse yeni migration gerekir.
   - `flight`: `SCHEDULED`, `BOARDING`, `DELAYED`, `DEPARTED`, `ARRIVED`, `CANCELLED`
   - `reservation`: `PENDING`, `CONFIRMED`, `CANCELLED`
   - `trip_type`: `ONE_WAY`, `ROUND_TRIP`, `MULTI_CITY`
   - `ticket`: `ISSUED`, `CHECKED_IN`, `BOARDED`, `CANCELLED`
   - `payment`: `PENDING`, `SUCCEEDED`, `FAILED`, `REFUNDED`
   - `role`: `CUSTOMER`, `ADMIN`
   - `tier`: `BASIC`, `SILVER`, `GOLD`, `PLATINUM`
4. **Özellik listesi:** Eklenecek veya çıkarılacak bir şey var mı?
5. **Proje tanımı ve teslim tarihi:** Rubrik dışında bir belge var mı, son tarih ne?
6. **Mevcut rapor:** Rapor için daha önce yazılmış bir şey var mı?
