# ARTAGO | PRD v3 dan rancangan teknis

Status draf untuk uji pribadi. Acuan awal adalah PRD v2 dan sepuluh layar Stitch. Dokumen ini mencatat perubahan tanpa mengubah berkas sumber.

## 1. Sasaran

Satu pengguna dapat melihat berapa yang dibelanjakan dan diterima pada periode tertentu, memperbaiki transaksi yang terlewat, dan membawa riwayat ke HP baru. Perangkat uji utama adalah iQOO Z7 5G dengan Android 15 dan Funtouch OS 15. Rilis awal berupa APK pribadi bertanda tangan. Distribusi publik belum diputuskan.

Keputusan pengguna mencakup nama ARTAGO, penggunaan pribadi, dan perangkat. Kebutuhan login serta pemulihan saat pindah HP disimpulkan dari jawaban pengguna. Login Google, penyedia cadangan, jadwal, dan batas penyimpanan berikut merupakan usulan teknis.

Di luar versi pertama ada penggunaan bersama, dashboard admin, pembayaran, akses kredensial bank, sinkronisasi dua arah beberapa HP, dan peluncuran publik.

## 2. Pengalaman utama

- Pengaturan awal meminta sumber dana dan saldo awal opsional per akun. Jelaskan cakupan akses notifikasi Android sebelum membuka pengaturan sistem. Izinkan penggunaan manual tanpa akses dan tanpa koneksi.
- Beranda menampilkan total masuk dan keluar, jumlah item perlu ditinjau bila ada, lalu transaksi terbaru. Bedakan kondisi tanpa transaksi, izin mati, dan layanan terputus. Tampilkan waktu terakhir layanan terhubung terpisah dari waktu transaksi terakhir terbaca.
- Periode meliputi hari ini, minggu ini mulai Senin, bulan ini, serta tanggal awal sampai akhir inklusif. Tampilkan kolom tanggal hanya saat rentang khusus dipilih. Tolak tanggal akhir sebelum tanggal awal. Gunakan zona waktu HP dan interval dari awal hari pertama hingga sebelum awal hari setelah tanggal akhir.
- Tambah dan ubah menyediakan nominal rupiah, tanggal, jam, jenis, sumber, kategori dan catatan opsional. Transfer meminta dua akun berbeda dan biaya opsional. Nominal utama wajib positif. Penghapusan meminta konfirmasi.
- Riwayat dapat difilter berdasarkan akun, kategori, dan tanggal. Subtotal harian adalah pemasukan dikurangi pengeluaran setelah filter. Transfer dan penyesuaian tetap terlihat dengan label tersendiri.
- Antrean menampilkan kutipan tersamarkan, alasan tinjauan, dan pilihan simpan, ubah, gabungkan dengan transaksi lama, atau buang. Item tanpa nominal harus dilengkapi sebelum disimpan.
- Pengaturan mencakup sumber dana, kategori, kesehatan layanan, pencocokan saldo, keamanan, akun, cadangan, pemulihan, dan penghapusan data. Menonaktifkan sumber mempertahankan riwayat.
- Pertahankan gaya Stitch, IBM Plex Sans, warna utama #1F4D3A, latar #FAFAF7, format Rp64.500 dan 22 Des 2026. Uji angka panjang dan ukuran teks besar.

## 3. Aturan pencatatan

1. Proses hanya aplikasi yang dipilih. Verifikasi identitas aplikasi sumber pada perangkat. Jangan menebak nama paket atau format dari contoh desain.
2. Saring sebelum penyimpanan. Abaikan OTP, promo, dan pesan tidak relevan. Bila isi berisiko, jangan simpan teks. Simpan hanya informasi yang diperlukan untuk pencocokan. Hapus kutipan setelah ditinjau atau setelah tujuh hari, mana yang lebih dahulu. Jangan masukkan teks ke log atau cadangan.
3. Parser per sumber membedakan sukses, tertunda, gagal, dan tidak pasti. Hanya transaksi sukses terkonfirmasi berstatus OK masuk laporan dan saldo. Pembaruan status harus dapat diproses berulang tanpa menggandakan transaksi. Tandai waktu perkiraan bila hanya waktu notifikasi yang tersedia.
4. Cocokkan referensi sumber bila tersedia. Nominal dan waktu saja tidak cukup untuk menghapus atau menggabungkan entri. Tinjau benturan dengan input manual. Pertahankan koreksi pengguna saat notifikasi lama muncul kembali.
5. Transfer antarakun sendiri dicatat sekali. Biaya admin menjadi pengeluaran terkait. Transfer masuk dari pihak lain tidak otomatis dianggap transfer internal. Jika kepemilikan akun tidak jelas, minta tinjauan.
6. Usulan refund mengurangi pengeluaran pada tanggal dana kembali dan ditautkan ke pembelian. Tinjau refund tanpa pasangan atau yang melebihi sisa nilai pembelian. Cashback tunai dicatat sebagai pemasukan, diskon langsung mengurangi harga beli.
7. Saldo tercatat dihitung sejak waktu saldo awal, termasuk arus transfer dan penyesuaian. Selisih adalah saldo aktual dikurangi saldo tercatat. Kolom kosong dilewati. Saldo awal yang belum diisi ditandai belum diketahui. Riwayat sebelum saldo awal tetap masuk laporan periode terkait.

## 4. Rancangan teknis

Kotlin, Jetpack Compose, Material 3, ViewModel, Coroutines/Flow, Room, DataStore. Layar membaca data lokal. Semua jalur input menggunakan aturan validasi dan perhitungan yang sama. Simpan perubahan terkait dalam satu transaksi database.

| Entitas | Data dan batasan penting |
|---|---|
| accounts | ID stabil, nama, tipe, saldo awal opsional, waktu awal, aktif |
| source_bindings | Identitas aplikasi terverifikasi, akun terkait, status pilihan pada perangkat |
| categories | ID, nama, jenis, aktif |
| transactions | ID, akun, tujuan, kategori, jenis, nominal Long rupiah, waktu kejadian, asal, status, merchant, catatan, ID transaksi terkait |
| notification_events | ID, identitas sumber, referensi jika tersedia, kunci notifikasi, waktu, versi parser, status, kutipan sementara tersaring |
| transaction_events | Pasangan unik ID transaksi dan ID peristiwa agar dua sisi transfer dapat ditautkan |
| reconciliations | Akun, waktu, saldo tercatat, saldo aktual, ID penyesuaian |

Tambahkan jenis REFUND pada model v2. Hanya ADJUSTMENT boleh bernilai negatif. Indeks laporan pada status dan waktu serta akun dan waktu. Versikan skema dan uji migrasi tanpa menghapus data.

## 5. Login, keamanan, dan pindah HP

Usulan awal memakai satu HP aktif. ARTAGO tetap berfungsi offline setelah akun dikaitkan. Login Google mengidentifikasi akun. Akses cadangan Google Drive diminta terpisah saat fitur diaktifkan. Gunakan ruang aplikasi appDataFolder dengan izin drive.appdata. Ini mengubah batasan v2 tentang internet dan penyimpanan lokal. Belum diperlukan server milik sendiri.

- Lindungi penyimpanan lokal dengan enkripsi dan kunci perangkat melalui Android Keystore. Sediakan kunci layar aplikasi dengan biometrik atau kredensial perangkat. Kecualikan data sensitif dari backup otomatis dan transfer sistem yang tidak dikelola ARTAGO.
- Buat cadangan terenkripsi sebelum unggah memakai pustaka enkripsi teruji. Gunakan kode pemulihan yang disimpan pengguna terpisah dari HP. Minta pengguna memverifikasi kode sebelum mengaktifkan cadangan. Bila HP lama dan kode sama-sama hilang, login saja tidak dapat membuka cadangan.
- Cadangkan akun dana, kategori, transaksi, tautan transaksi, dan rekonsiliasi. Jangan sertakan token, kunci perangkat, teks notifikasi, atau izin sistem. Tampilkan jumlah item tinjauan yang tidak ikut dicadangkan.
- Usulkan cadangan harian bila ada perubahan dan jaringan tersedia, serta tombol Cadangkan sekarang. Tampilkan waktu sukses terakhir dan kegagalan. Pertahankan tiga versi terakhir yang valid. Sediakan ekspor file terenkripsi terpisah.
- Di HP baru, login dengan akun yang sama, pilih versi, masukkan kode, periksa integritas dan kompatibilitas, tampilkan pratinjau jumlah transaksi serta tanggal terakhir. Setelah konfirmasi, pulihkan secara atomik. Jangan unggah database kosong sebelum proses ini selesai.
- Jika ada data lokal, buat salinan aman sebelum menimpa. Batalkan bila salinan gagal. Jangan gabungkan dua riwayat secara otomatis. Aktifkan ulang akses notifikasi dan verifikasi sumber. Cegah HP lama menimpa versi lebih baru dengan memeriksa versi terakhir sebelum unggah.
- Simpan kunci penandatanganan APK dan cadangannya secara aman di luar repositori. Pisahkan penghapusan data lokal dan cadangan jarak jauh.

## 6. Urutan pengembangan dan uji penerimaan

| Tahap | Bukti kelulusan |
|---|---|
| 0. Validasi perangkat | Uji aplikasi diagnostik lokal tanpa internet pada iQOO. Catat sumber, versi, kondisi dan contoh tersamarkan. Tandai kasus yang belum teruji. |
| 1. Pencatatan lokal | Input, ubah, hapus, filter, dan semua periode lulus uji hitungan. Input manual rutin kurang dari 10 detik. |
| 2. Otomatisasi | Uji parser dengan sampel tersamarkan terpisah dari sampel pengembangan. Uji duplikasi, transfer, izin dicabut, dan sambung ulang. |
| 3. Pemulihan | Uji pindah perangkat, kode salah, file rusak, jaringan putus, akun berbeda, dan migrasi versi. Data lama harus tetap utuh jika gagal. |
| 4. Uji pribadi 14 hari | Bandingkan dengan riwayat resmi tiap sumber. Target minimal 90% transaksi bernotifikasi tercatat benar tanpa koreksi dan nol duplikasi di total. |

### Integrasi Rust untuk rilis final

Versi 0.9.1 menggunakan Kotlin dan Jetpack Compose. Untuk rilis final, gunakan Rust pada perhitungan agregat laporan melalui JNI. Pertahankan UI di Compose, penyimpanan di Room, dan integrasi notifikasi Android di Kotlin. Kirim data numerik per kumpulan transaksi tanpa teks notifikasi atau nama pemilik. Uji kesetaraan hasil sampai satu rupiah untuk transfer internal, biaya admin, QRIS, koreksi saldo, dan batas periode. Verifikasi pustaka native termuat di APK rilis dan jalur Rust benar-benar dijalankan pada iQOO Z7 5G. Ukur latensi dan penggunaan memori pada data yang sama sebelum menilai dampak performa.

### Skenario uji wajib

- SeaBank berkurang Rp101.000 dan GoPay bertambah Rp100.000 menghasilkan transfer Rp100.000, keluar Rp1.000, masuk Rp0.
- Dua pembelian sah masing-masing Rp15.000 menghasilkan pengeluaran Rp30.000. Pengiriman ulang satu peristiwa tidak mengubah total.
- Saldo tercatat Rp380.000 dan aktual Rp355.000 menghasilkan penyesuaian -Rp25.000 tanpa menambah pengeluaran.
- Transaksi Minggu pukul 23.59 dan Senin pukul 00.00 masuk minggu berbeda. Rentang satu hari mencakup transaksi terakhir hari tersebut.
- Uji GoPay, DANA, ShopeePay dan SeaBank saat layar terkunci, setelah restart, penghemat baterai aktif, izin dicabut lalu diberikan kembali, dan notifikasi terlambat. Mulai dengan pengaturan bawaan Funtouch OS. Catat perubahan hanya bila dibutuhkan.
- Bandingkan jumlah transaksi yang menghasilkan notifikasi dengan semua transaksi di riwayat resmi. Laporkan cakupan ini terpisah dari akurasi parser. Jangan menganggap notifikasi yang hilang dapat dipulihkan.

### Referensi implementasi

- [Layanan notifikasi Android](https://developer.android.com/reference/android/service/notification/NotificationListenerService)
- [Pengaturan cadangan Android](https://developer.android.com/identity/data/autobackup)
- [Otorisasi akses data Google](https://developer.android.com/identity/authorization)
- [Ruang aplikasi Google Drive](https://developers.google.com/workspace/drive/api/guides/appdata)
