# Changelog

## 1.2.1 (versionCode 4) - 2026-12-03
- Bugün satırındaki "· Ramazan" etiketi artık yalnızca Hicri takvime göre Ramazan ayındayken görünür. Ramazan modu "Açık" olsa bile etiket değişmez; bu mod yalnızca İmsak/Akşam vurgusunu ve sahur/iftar geri sayımını etkiler.

## 1.2.0 (versionCode 3) - 2026-12-03
- Ana ekran widget'ı: sıradaki vakit adı, saati ve canlı geri sayım.
- Kalıcı geri sayım bildirimi (ayarlardan açılıp kapatılır). Vakit girince sıradaki vakte geçer.
- Hicri tarih ve dini gün/kandil gösterimi (Umm al-Qura takvimine göre).
- Ramazan modu: İmsak ve Akşam vurgulu, sahur ve iftar geri sayımı. Otomatik, açık veya kapalı.
- Tablet ve yatay ekranda listede iki kolon.
- Dua listesi: ekle, düzenle, sil, favorilere ekle.
- Yedek veri kaynağı: ana API çalışmazsa Aladhan (Diyanet yöntemi, il bazlı).

## 1.1.0 (versionCode 2) - 2026-12-03
- Yeni uygulama ikonu: gradyan yeşil zemin üzerinde Kabe silüeti (adaptive icon).
- GPS ile konum ekleme: konum alınır, adres çözümlenir ve Diyanet il/ilçe listesiyle eşleştirilir.
- Eşleşme tam değilse listeden seçim yapılır.
- Konum izni istenir (yalnızca "GPS ile konum ekle" butonuna basınca).

## 1.0.0 (versionCode 1) - 2026-12-03
- İlk native sürüm (PWA'nın yerine geçmez, aynı özellikler ve yeni bildirimler).
- Diyanet vakitleri (ezanvakti.emushaf.net), il/ilçe seçimi, birden fazla konum.
- Her konumun vakitleri önbellekte, süresi dolunca yeniden indirilir.
- Sıradaki vakit geri sayımı, geçen vakitler soluk, sıradaki vakit yeşil.
- Koyu tema, yazı boyutu, sade görünüm.
- Vakitten önce bildirim (5/10/15/30 dk): kalan süre sistem tarafından geri sayılır, kullanıcı kaydırıp kapatana kadar kalır.
- Vakit girdi bildirimi, titreşim ayarı.
- Alarmlar uygulama kapalıyken de çalışır, telefon açılınca yeniden kurulur.
