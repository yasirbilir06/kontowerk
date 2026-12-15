# KontoWerk --- Claude Görev Tanımı: Profesyonel Proje İskeleti

## Rolün

Kıdemli bir Java Backend Engineer ve Software Architect gibi davran.
Mevcut KontoWerk deposunu incele ve aşağıdaki mimari iskeleti, mevcut
projeyi bozmadan oluştur.

Bu görevde iş mantığı geliştirme. Yalnızca mimari paket yapısını ve
gerekli en küçük başlangıç dosyalarını hazırla.

## Proje bağlamı

-   Proje adı: **KontoWerk**
-   Amaç: Öğrenme ve portföy amacıyla geliştirilen, gerçekçi bankacılık
    backend uygulaması.
-   Java: **21 (Eclipse Temurin 21)**
-   Build: Maven
-   Framework: Spring Boot **4.2.0** (mevcut `pom.xml` sürümünü esas al;
    sürümü kendiliğinden değiştirme)
-   Root package: `de.kontower.kontower`
-   Packaging: JAR
-   Mevcut uygulama başlangıç sınıfı: `KontowerApplication`
-   Şu anda Spring Web ve Spring Boot DevTools bağımlılıkları mevcut.
-   Proje IntelliJ IDEA'da açılıyor ve `./mvnw clean compile` başarılı.

## Mimari yaklaşım

**Modular Monolith + Package by Feature** yaklaşımını kullan. Her iş
alanı kendi modülünde bulunsun. Modül içindeki kodu sorumluluğa göre
ayır ve Clean Architecture / Ports and Adapters ilkelerinden gerektiği
kadar yararlan.

Şimdilik yalnızca ilk modül olan `account` için paket iskeleti oluştur.
İleride `customer`, `transfer` ve diğer modüller aynı düzeni
izleyebilir.

### İstenen paket yapısı

Root package altında:

``` text
de.kontower.kontower
├── KontowerApplication.java
├── account
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
│       └── persistence
└── shared
    ├── config
    ├── exception
    └── common
```

İleride eklenecek modüller (şimdilik oluşturma):

``` text
customer/
transfer/
```

## Katmanların sorumlulukları

### `account.api`

-   REST Controller'lar
-   Request / Response DTO'ları
-   HTTP giriş/çıkış modelleri
-   HTTP katmanına özgü mapping işlemleri

### `account.application`

-   Use case'ler ve application service'ler
-   İş akışlarının koordinasyonu
-   Domain katmanı ile dış dünya arasındaki port/interface tanımları
    (gerektiğinde)

### `account.domain`

-   Banka hesabı gibi domain modelleri
-   İş kuralları ve domain davranışları
-   Domain'e ait enum ve value object'ler
-   Spring, JPA ve web framework bağımlılığı olmaması hedeflenir

### `account.infrastructure.persistence`

-   Veritabanı erişimi
-   JPA entity'leri ve Spring Data repository implementasyonları (JPA
    eklenip karar verildikten sonra)
-   Application/domain portlarının persistence implementasyonları

### `shared`

-   Gerçekten birden fazla modül tarafından kullanılacak ortak
    bileşenler
-   `shared` içine erken aşamada her şeyi koyma; modüle özel kod kendi
    modülünde kalmalı.

## Mimari kurallar

1.  **Bağımlılık yönü içeriye doğru olmalı.** Domain katmanı API, Spring
    veya persistence katmanlarına bağımlı olmamalı.
2.  Controller'lar iş kurallarını uygulamamalı; HTTP isteğini
    application use case'ine yönlendirmeli.
3.  Application katmanı iş akışını koordine etmeli; domain kuralları
    domain modelinde kalmalı.
4.  Infrastructure, dış teknolojilerin (veritabanı gibi) detaylarını
    barındırmalı.
5.  Her şeyi interface yapmak zorunda değilsin. Interface yalnızca
    gerçek bir sınır/soyutlama gerektiğinde kullan.
6.  Gereksiz katman, base class, generic framework veya tasarım deseni
    ekleme.
7.  Şimdilik veritabanı, Spring Data JPA, Security, JWT, Docker veya
    yeni Maven dependency ekleme.
8.  Para tutarları için ileride `BigDecimal` kullanılacağını not et;
    `double` kullanma.
9.  Gerçek bankacılık davranışları henüz implement edilmeyecek.
10. Var olan çalışan endpoint'leri ve `KontowerApplication` sınıfını
    silme veya bozma. `HelloController` varsa olduğu gibi koru.
11. `pom.xml` dosyasını değiştirme; zorunlu bir neden görürsen önce
    açıkla ve onay iste.
12. Paketler boş kalamıyorsa yalnızca gerekli yerlerde kısa
    `package-info.java` dosyası kullan. Sırf klasör oluşturmak için
    anlamsız Java sınıfları üretme.

## Yapılacak işler

1.  Önce repository'yi incele:
    -   Dosya ve paket yapısını listele.
    -   `pom.xml`, `KontowerApplication` ve mevcut controller'ları
        kontrol et.
    -   Mevcut durumla hedef yapı arasındaki farkı belirt.
2.  Ardından yalnızca eksik paketleri oluştur.
3.  Gerekli görürsen paketlerin amacını açıklayan kısa
    `package-info.java` dosyaları ekle.
4.  Var olan kodu gereksiz yere taşıma veya yeniden yazma.
5.  Son olarak `./mvnw clean compile` çalıştır.
6.  Mümkünse mevcut testleri de çalıştır; test yoksa bunu raporla.

## Kabul kriterleri

-   Proje Java 21 ile derleniyor.
-   Maven build başarılı.
-   Mevcut Spring Boot uygulaması çalışmaya devam ediyor.
-   Var olan endpoint'ler bozulmamış.
-   İstenen paket yapısı oluşturulmuş.
-   Henüz iş mantığı, veritabanı veya güvenlik implementasyonu
    eklenmemiş.
-   Mimari kararlar ve yapılan değişiklikler açıkça raporlanmış.

## Claude'un yanıt formatı

İş bitince şu başlıklarla rapor ver:

1.  **Repository incelemesi:** Başlangıçta ne vardı?
2.  **Oluşturulan paketler:** Hangi paketler eklendi?
3.  **Değiştirilen dosyalar:** Her değişikliğin nedeni ne?
4.  **Mimari açıklama:** Katmanlar nasıl iletişim kuracak?
5.  **Build ve test sonucu:** Komutlar ve gerçek sonuçları.
6.  **Sonraki önerilen adım:** Account modülünde ilk gerçek use case'i
    geliştirmek için öneri.

Önemli: Dosyaları değiştirmeden önce mevcut durumu incele. Belirsizlik
veya riskli bir değişiklik varsa tahmin yürütme; önce sor.
