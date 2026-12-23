# Artago 1.0.4

Modul `ledger` adalah aplikasi Android utama untuk pencatatan manual dan tinjauan notifikasi. Modul `app` adalah alat uji terpisah.

## Widget arus kas

Di **Pengaturan → Tambah widget**, konfirmasi penempatan di layar utama. Jika launcher tidak mendukung pemasangan dari aplikasi, tekan lama area kosong di layar utama, buka **Widget**, lalu pilih **Artago · Arus kas**. Sisakan ruang 4 × 2.

Ketuk **Hari ini**, **Minggu** (sejak Senin), atau **Bulan** (sejak tanggal 1). Setiap widget menyimpan pilihan sendiri. Ketuk area nominal untuk membuka Artago. Hanya transaksi tersimpan yang dihitung. Angka arus kas di widget tetap terlihat saat total saldo di Beranda disembunyikan. Android mengatur jadwal penyegaran berkala. Ketuk periode untuk menyegarkan langsung.

## Navigasi dan pengaturan

Ketuk atau geser langsung di bilah navigasi bawah untuk berpindah tab. Kontrol jenis transaksi dan periode laporan juga bisa digeser. Indikator mengikuti jari lalu berhenti pada pilihan saat jari dilepas. Bilah navigasi mengambang di atas daftar. Konten dapat digulir di belakangnya. Pada Android 12 ke atas dengan akselerasi grafis, bagian di balik bilah tampak buram. Saat ditahan, indikator terangkat dan membesar. Tombol dan kartu mengikuti arah geseran pendek dan memantul saat dilepas. Cahaya lembut mengikuti titik sentuh di dalam komponen dan di tepinya. Tahan lalu tarik ke atas, bawah, kanan, kiri atau diagonal untuk meregangkan tombol asal. Geser langsung untuk menggulir daftar. Menahan tombol angka tidak mengubah nominal. Tahan tombol hapus untuk mengosongkan nominal.

Di Beranda, **Tambah transaksi** ada tepat di bawah saldo dan di atas Arus kas. Pada tab Transaksi, tombol ini ada di bawah judul sebelum filter. Tombol ikut bergulir bersama konten. Jika belum ada rekening aktif, gunakan **Tambah sumber dana** di posisi yang sama.

Di **Pengaturan**, bagian **Keuangan & data** berisi target, pencocokan saldo dan cadangan. **Pencatatan pintar** mengelompokkan otomatisasi, identitas pemilik rekening, dan izin. Ketuk **Akses notifikasi** untuk membuka rincian dan tombol izin. Di **Sumber dana**, ketuk rekening untuk memeriksa atau mengganti aplikasi yang ditautkan.

## Cadangan dan pemulihan lokal

1. Buka **Pengaturan → Cadangan & pemulihan → Buat cadangan**. Catat kode 32 karakter di tempat aman terpisah dari HP. Setiap file memakai kode acak sendiri. Artago tidak menyimpan kode untuk dibuka kembali.
2. Masukkan ulang kode, pilih lokasi file baru lewat Android, lalu tunggu konfirmasi bahwa file sudah dibaca ulang. Simpan salinan file di luar HP untuk mengantisipasi perangkat hilang. Jangan hapus data asli untuk menguji cadangan.
3. Gunakan **Periksa atau pulihkan file** dan masukkan kode. Pratinjau menampilkan jumlah sumber dana, transaksi, target dan tanggal transaksi terakhir tanpa menulis ke buku. Jika kode hilang, Artago tidak bisa memulihkannya.
4. Pada instalasi kosong, periksa pratinjau sebelum mengetuk **Pulihkan ke buku kosong**. Pemulihan dijalankan dalam satu transaksi database. Jika buku sudah berisi data, hanya pratinjau yang tersedia. Periksa kembali saldo, hubungkan ulang aplikasi bank, masukkan nama pemilik dan tinjau izin notifikasi di perangkat baru.

File .artago versi 1 memakai AES-128-GCM dengan kunci acak dan nonce 12 byte. Batas ukuran 16 MiB dan 100.000 transaksi. File memuat sumber dana termasuk saldo awal, transaksi berikut kategori, catatan, asal dan biaya, transfer, penyesuaian saldo serta target pengeluaran. Tautan aplikasi aktif, pengaturan, antrean tinjauan, riwayat pemrosesan notifikasi, dan rencana tabungan atau tagihan yang sudah diarsipkan tidak disalin. Enkripsi file ini berlaku khusus pada cadangan. Tidak ada sinkronisasi otomatis.

## Total saldo dan rincian bulanan

**Total saldo** menjumlahkan saldo seluruh rekening aktif yang memiliki saldo awal, termasuk tunai, dompet digital dan usaha. Setiap saldo mencakup saldo awal serta seluruh transaksi dan penyesuaian sampai hari ini menurut zona waktu perangkat. Ikon informasi menandai rekening yang belum dihitung. Ketuk kartu untuk melihat **Saldo seluruh waktu** dan saldo setiap rekening. Untuk membandingkan saldo awal dan akhir per bulan, pilih **Lihat riwayat bulanan**.

Saldo awal rekening diterapkan sebelum seluruh riwayatnya. Perubahan saldo awal, transaksi lama, atau status aktif rekening juga mengubah perhitungan bulan lalu. Rekening tanpa saldo awal ditandai dan dapat dilengkapi dari rincian kartu. Transfer antara rekening yang dihitung dan rekening di luar perhitungan muncul sebagai baris terpisah. Pemasukan dan pengeluaran pada rincian saldo hanya menggunakan rekening yang dihitung. Arus kas dan Laporan menggunakan semua rekening.

## Target pengeluaran

Di Beranda atau Pengaturan, buka **Target pengeluaran** dan ketuk **Tambah target**. Pilih semua pengeluaran atau satu kategori. Batas berlaku setiap bulan dan penggunaan dihitung ulang sejak tanggal 1. Ketuk kartu untuk mengubah atau menghapus target. Data tabungan dan tagihan versi lama tetap tersimpan dan tidak digunakan.

Ketuk **Aktifkan notifikasi** lalu izinkan Artago mengirim peringatan. Izin ini terpisah dari akses membaca notifikasi transaksi. Saat pengeluaran tercatat melampaui batas, Beranda, detail target, dan notifikasi menampilkan kelebihannya. Tepat di batas belum memicu notifikasi. Notifikasi satu baris menampilkan selisih, misalnya **Lewat batas Rp35.000**. Ketuk untuk melihat rinciannya. Android dapat menampilkan banner saat pengeluaran melewati batas atau saat kamu menyimpan batas baru di bawah pengeluaran bulan ini. Transaksi berikutnya hanya memperbarui nominal tanpa mengulang banner. Setelah disapu, peringatan untuk batas yang sama baru muncul saat pengeluaran kembali dalam batas lalu melampauinya lagi atau pada bulan baru. Tampilan banner mengikuti izin notifikasi mengambang dan mode Jangan Ganggu di HP.

## Panduan transaksi

1. Buka Artago, ketuk Tambah sumber dana, lalu masukkan nama dan jenis. Tambahkan rekening lain melalui Pengaturan. Saldo awal dihitung sebelum semua transaksi yang dimasukkan, termasuk transaksi bertanggal mundur.
2. Ketuk **Tambah transaksi**, masukkan nominal di keypad lalu tekan **Simpan**. Sumber pengeluaran manual terbaru yang aktif dipilih lebih dulu. Ketuk nama rekening untuk mengganti sumber. Ketuk atau geser kursor hijau di angka untuk menyisipkan digit. Saat angka disorot, mengetik akan mengganti nominal. Kursor juga tersedia di biaya, target pengeluaran dan pencocokan saldo. Tahan tombol hapus untuk mengosongkan nominal. Ketuk baris catatan untuk mengubah waktu dan tanggal.
3. Ketuk periode di Beranda atau Transaksi untuk mengatur tanggal. Ketuk transaksi untuk mengubah atau menghapusnya. Di Pengaturan, periksa saldo tiap akun.

4. Di Pengaturan, ketuk sumber dana, pilih aplikasi resmi lewat **Pilih aplikasi**, lalu simpan. Nama aplikasi menggantikan tombol di baris yang sama. Satu aplikasi dapat dikaitkan ke satu sumber dana. Ketuk **Ganti** untuk memilih aplikasi lain atau melepaskan kaitan, lalu simpan.
5. Aktifkan akses notifikasi untuk **Artago** bila diinginkan. Android memberi akses luas. Isi notifikasi hanya diperiksa untuk aplikasi pilihan yang aktif. Akses ARTAGO Uji terpisah dan dapat dicabut.
6. Periksa usulan transaksi di Beranda. Hanya notifikasi dengan satu nominal rupiah yang dikenali dan pola yang cocok dapat diusulkan. Teks asli tidak disimpan. Periksa jenis, waktu dan nominal. Saran tidak masuk laporan sebelum disimpan.

## Laporan

Ketuk **Laporan → Custom** untuk membuka kalender. Pilih tanggal awal lalu akhir, atau terapkan langsung untuk satu hari. Geser kalender ke kiri atau kanan untuk mengganti bulan. Ketuk **Dari** atau **Sampai** untuk memilih bagian rentang yang ingin diatur. Tombol **Ke hari ini** memilih tanggal hari ini. Perubahan baru berlaku setelah mengetuk **Terapkan**. Menutup kalender membatalkan pilihan.

Tab **Laporan** menggunakan semua rekening dan membuka bulan berjalan hingga hari ini. Pemilihan periode di tab ini terpisah dari Beranda. Hari ini dibandingkan dengan kemarin. Minggu berjalan dihitung dari Senin sampai hari ini dan dibandingkan dengan hari yang sama minggu lalu. Bulan berjalan dibandingkan dengan tanggal setara bulan lalu, dibatasi hari terakhir bulan tersebut. Saat akhir bulan, kedua bulan dibandingkan penuh. Rentang khusus dibandingkan dengan rentang tepat sebelumnya yang sama panjang.

Geser grafik batang untuk melihat tanggal lain. Ketuk batang atau label tanggal untuk melihat nominal. Periode satu hari dibagi menjadi enam interval empat jam. Periode 2–31 hari ditampilkan per hari dan rentang yang lebih panjang dikelompokkan menjadi paling banyak 12 bagian. Hari tanpa transaksi termasuk dalam penyebut rata-rata. Data yang terlewat atau riwayat yang belum lengkap dapat memengaruhi hasil.

Kategori diurutkan dari pengeluaran terbesar dengan persentase dari total periode. Ketuk kategori untuk melihat transaksi penyusunnya. Untuk transfer dan penjualan QRIS, hanya biaya masuk grafik pengeluaran. Penjualan QRIS masuk ke pemasukan gabungan dan biaya layanan ke pengeluaran. Saran yang belum disimpan tidak masuk laporan.

## Pencatatan pintar

**Artago 1.0** memulai mode tinjauan manual, termasuk setelah memperbarui 0.9.7. Sakelar **Pencatatan otomatis** mengatur penyimpanan langsung. Deteksi tetap berjalan saat sakelar mati, selama izin akses notifikasi aktif dan sumber terhubung.

1. Di **Pengaturan → Akses notifikasi**, periksa status **Terhubung** dan jumlah aplikasi. Bila terputus, ketuk **Sambungkan ulang**.
2. Kembali ke layar utama HP. Artago memakai layanan pendengar notifikasi Android tanpa perlu membuka layar Artago. Pembayaran harus menghasilkan notifikasi dari aplikasi yang ditautkan. Jangan paksa berhenti. Jika sistem membatasi Artago, periksa pengaturan aktivitas latar belakang di HP.
3. Di **Beranda → Perlu ditinjau**, buka satu baris. Pilih **Konfirmasi pengeluaran** atau **Konfirmasi pemasukan** bila sudah cocok. Untuk transaksi yang memerlukan pemeriksaan, gunakan **Tinjau** lalu **Simpan**. Pilih **Buang** untuk mengabaikan.
4. Saat tersambung kembali, Artago memeriksa notifikasi pilihan yang masih aktif, maksimal 24 jam sejak diterbitkan dan sejak akses serta tautan aktif. Pemulihan selalu masuk tinjauan. Notifikasi yang sudah hilang saat layanan terputus tidak dapat diambil kembali. Notifikasi yang sama persis tidak dimasukkan lagi setelah dikonfirmasi atau dibuang.


Untuk saran bertanda **Nama pemilik cocok**, periksa rekening di kartu lalu ketuk **Konfirmasi transfer**. Gunakan **Ke** untuk memilih tujuan atau **Dari** untuk memilih sumber saat dana diterima. Rekening yang dikenali, pasangan yang sesuai, atau satu-satunya rekening lain dapat terpilih lebih dulu. Konfirmasi cepat mencatat biaya nol. Bila ada biaya, buka detail untuk mengubah nominal dan biaya sebelum menyimpan. Konfirmasi hanya mencatat perpindahan di Artago dan tidak mengirim uang.

Ketuk tumpukan **Perlu ditinjau** di Beranda. Buka baris mana pun untuk melihat detail, atau ketuk **Pilih** untuk memilih beberapa saran. **Pilih semua** hanya memilih saran yang tersedia saat diketuk. Pilih tujuan bersama jika semua pilihan adalah transfer yang belum memiliki tujuan. Cek nominal dan tujuan di konfirmasi sebelum menyimpan. Buang hanya saran yang memang tidak dibutuhkan. Pasangan atau konflik transfer tertentu perlu ditinjau terpisah.

Saat **Pencatatan otomatis** aktif, transfer keluar sukses dengan nominal tunggal, nama pemilik lengkap, dan satu rekening tujuan aktif yang sesuai dapat disimpan sebagai transfer internal. Contohnya, buat rekening bernama SeaBank dan masukkan nama lengkap di Pengaturan. Nama yang disamarkan, rekening ambigu, biaya yang tidak jelas, dan kemungkinan duplikasi tetap perlu ditinjau. Saran lama tidak diproses ulang karena teks notifikasi tidak disimpan.

Di Pengaturan, ketuk **Pemilik rekening** dan isi nama lengkap. Pisahkan variasi dengan titik koma. Nama hanya disimpan di perangkat. Pencocokan mengabaikan kapitalisasi dan spasi berlebih. Nama yang terlihat pada notifikasi menjadi petunjuk untuk meninjau transfer, bukan bukti bahwa kedua rekening milik pengguna.

Jika ada satu notifikasi transfer dan satu penerimaan bernominal sama pada dua rekening dalam lima menit, pilih **Tinjau sebagai satu transfer**. Cek arah, waktu, dan biaya. Menyimpan akan menyelesaikan kedua saran bersama. Jika pasangan meragukan, tinjau satu per satu.

**Pencatatan otomatis** awalnya mati. Saat aktif, pembayaran sukses dengan satu nominal dan merchant yang dikenali dapat langsung dicatat. Aturan awal mencakup GoFood, GoRide, GoCar, Indomaret, Alfamart dan PLN. Kategori mengikuti catatan terkoreksi atau terkonfirmasi terbaru untuk merchant tersebut. Notifikasi berulang persis diabaikan. Nominal yang sama pada rekening sama atau pembaruan kunci notifikasi dalam satu jam dapat diarahkan ke antrean. Ini heuristik yang bisa melewatkan atau salah mengenali transaksi. Verifikasi berkala dengan riwayat resmi.

Ketuk ikon mata di samping **Total saldo** untuk menyembunyikan atau menampilkan angka tersebut. Artago mengingat pilihan ini saat dibuka kembali. Nominal lain termasuk rincian bulanan, laporan, widget dan notifikasi tetap terlihat. **Cocokkan saldo** membuat penyesuaian yang mengubah saldo saja. Periksa dulu transaksi terlewat agar tidak mencatat selisih dua kali.

## Saldo dan arus kas

Filter tanggal di Beranda mengubah arus kas dan riwayat tanpa mengubah total saldo.

Gunakan Transfer untuk perpindahan antarrekening sendiri. Isi nominal yang diterima rekening tujuan. Ketuk Biaya admin untuk memasukkan biaya lewat keypad. Hanya biaya yang masuk pengeluaran.

## Penjualan QRIS dan pencairan

Di Pengaturan, buat atau ubah akun usaha menjadi **Merchant / Usaha**. Hubungkan dengan aplikasi merchant jika ingin mencoba pembacaan notifikasi. Buat sumber terpisah untuk GoPay pribadi. Pilih **Tambah transaksi** di Beranda. Pilih salah satu cara pencatatan secara konsisten.

- Bila kedua saldo dicatat, gunakan **Masuk → Penjualan QRIS** untuk nilai bruto pelanggan dan isi biaya layanan dari bukti transaksi. Gunakan **Transfer** untuk mencatat transfer dari saldo usaha ke rekening sendiri. Masukkan jumlah bersih yang diterima dan hanya biaya tambahan saat pencairan. Artago tidak memindahkan uang.
- Bila hanya rekening pribadi yang dicatat, catat penerimaan bersih satu kali. Jangan tambahkan penjualan bruto yang sama.

Untuk contoh uji, penjualan Rp100.000 dengan biaya layanan Rp1.000 menambah saldo usaha Rp99.000. Pencairan Rp98.000 dengan biaya tambahan Rp1.000 mengurangi saldo usaha Rp99.000 dan menambah saldo pribadi Rp98.000. Laporan menunjukkan pemasukan Rp100.000 dan pengeluaran Rp2.000.

Pola notifikasi merchant masih diuji dengan contoh buatan. Notifikasi dengan beberapa nominal berbeda dilewati. Periksa kemungkinan transfer yang sama dalam 24 jam sebelum menyimpan. Peringatan ini tidak otomatis menggabungkan atau membuang saran.

Untuk transfer internal yang disimpan otomatis, satu notifikasi penerimaan dengan nama pemilik cocok, nominal yang sama dan rekening tujuan yang sama dalam lima menit dapat dicocokkan otomatis. Penerimaan tambahan tetap ditinjau. Verifikasi kedua sisi di riwayat resmi jika beberapa transaksi serupa terjadi berdekatan.

## Build Android

Data tersimpan lokal. Buat cadangan sebelum berganti perangkat. Menghapus aplikasi menghapus database lokal.

~~~powershell
./gradlew.bat :ledger:testDebugUnitTest :ledger:assembleRelease -PartagoPersonal=true
~~~

APK pribadi tersedia di `ledger/build/outputs/apk/release/ledger-release.apk`. Varian ini tidak mengaktifkan debugging. Opsi `artagoPersonal` menggunakan kunci debug lokal yang sama dengan 0.9.7 agar APK dapat dipasang sebagai pembaruan pribadi. Jangan distribusikan APK tersebut ke publik. Untuk distribusi, hilangkan opsi tersebut dan tandatangani artefak release dengan kunci produksi terpisah. Kunci berbeda memerlukan rencana migrasi data.

## ARTAGO Uji 0.1

APK diagnostik pribadi untuk menguji pola notifikasi transaksi di iQOO Z7 5G. Belum menghitung saldo atau menyimpan buku transaksi.

## Uji di perangkat

1. Pasang APK debug dari build lokal. Buka **ARTAGO Uji** lalu pilih **Pilih aplikasi**. Cari aplikasi keuangan yang memang digunakan. Periksa nama dan identitas paket sebelum memilih.
2. Ketuk **Buka akses notifikasi**. Android memberikan akses luas ke notifikasi yang tersedia bagi layanan ini. Jika tidak nyaman, jangan aktifkan. Kembali ke ARTAGO dan tunggu status Terhubung.
3. Ketuk **Mulai uji**. Biarkan aplikasi berjalan di latar belakang. Tunggu transaksi rutin berikutnya. Tidak perlu membuat pembayaran khusus. Notifikasi lama tidak diambil.
4. Kembali ke aplikasi dan ketuk **Hentikan uji**. Bandingkan jumlah sampel dengan notifikasi yang benar-benar muncul. Catat sumber, jenis aktivitas, status berhasil atau gagal, dan apakah layar terkunci. Hindari mencatat informasi rekening atau kode keamanan.
5. Periksa pola sebelum memilih **Ekspor JSON**. Pilih folder lokal pribadi. Hanya bagikan pola yang sudah diperiksa. Hapus sampel dan cabut akses dari pengaturan setelah uji selesai.

Sesi dibatasi 100 sampel. Pilihan sumber dan sampel berada di memori dan hilang bila proses dihentikan. Ekspor bertahan di lokasi tujuan. Menghapus sampel di aplikasi tidak menghapus berkas hasil ekspor.

Filter berbasis daftar kata dapat melewatkan variasi bahasa, menyamarkan nama yang mirip kata umum secara tidak sempurna, atau menganggap pesan lain sebagai transaksi. Tanda kunci yang pernah muncul hanya menunjukkan penggunaan ulang identitas notifikasi. Jangan memakai tanda ini untuk menyimpulkan transaksi ganda.

## Build Windows

Gunakan Android Studio dengan JDK bawaan dan Android SDK Platform 36.1. Pastikan lokasi SDK tersedia melalui local.properties atau ANDROID_HOME.

~~~powershell
./gradlew.bat :app:testDebugUnitTest :app:assembleDebug
~~~

Hasil build ada di app/build/outputs/apk/debug/app-debug.apk. Jangan masukkan ekspor, local.properties atau kunci penandatanganan ke Git.

## Tipografi

Artago menyertakan Plus Jakarta Sans dari [Google Fonts](https://github.com/google/fonts/tree/main/ofl/plusjakartasans) dalam bobot 400, 500 dan 700. Lihat [lisensi SIL Open Font License](ledger/src/main/assets/PlusJakartaSans-OFL.txt).
