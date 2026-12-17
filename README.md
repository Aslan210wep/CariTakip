# Cari Takip Android

- Android Studio ile `CariTakip` klasörünü açın.
- Gradle senkronizasyonunu tamamlayın.
- Üst menüden **Build > Build Bundle(s) / APK(s) > Build APK(s)** seçin.
- APK genellikle `app/build/outputs/apk/debug/app-debug.apk` konumunda oluşur.

## Özellikler
- Müşteri adı ve telefon kaydı
- Adet x birim fiyat ile satış/borç kaydı
- Satış formunda adet × birim fiyat ile otomatik toplam ve alınan ödeme sonrası kalan hesaplama
- Tahsilat kaydı
- Otomatik bakiye hesabı
- Müşteri bazında hareket geçmişi
- Her harekete cihazın yerel tarih/saatini otomatik ekleme
- Müşteri cari ekstresini WhatsApp üzerinden paylaşma (WhatsApp yoksa paylaşım menüsü)
- SQLite ile cihazda yerel saklama; internet izni veya sunucu gerektirmez

## Önemli
Bu ilk sürüm temel cari takip iskeletidir. Uygulamayı kaldırmak veya uygulama verilerini temizlemek yerel kayıtları silebilir. Düzenli yedekleme/dışa aktarma özelliği sonraki sürüme eklenmelidir.


## GitHub Actions ile APK derleme
Proje kök dizinini GitHub deposuna `main` dalına yükleyin. GitHub Actions, `Build CariTakip APK` iş akışını otomatik çalıştırır. İşlem tamamlandığında Actions > ilgili çalıştırma > Artifacts bölümünden `CariTakip-debug-apk` dosyasını indirin. Bu bir test/debug APK'sıdır; Play Store dağıtımı için ayrıca release imzalama yapılandırması gerekir.
