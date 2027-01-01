# Riwayat Pembaruan PoinTask

• Panel Admin profesional 3D glass: dashboard, pengguna, task, laporan, pengaturan
• Dashboard statistik real-time: pengguna, task, poin, bonus, transaksi, grafik
• Kelola pengguna: pencarian, filter status/VIP, detail, edit, blokir, hapus, kelola poin
• Setiap perubahan saldo tercatat lengkap di transaksi dan log admin
• Kelola task: tambah, edit, duplikat, aktif/nonaktif, hapus, kategori, thumbnail, durasi
• Task aplikasi mendukung package name, durasi install, dan thumbnail dari admin
• Laporan dan analitik dengan grafik, top pengguna, ekspor CSV/Excel/PDF
• Pengelolaan bonus, penukaran poin, referral, notifikasi, dan hak akses admin
• Firebase Rules membatasi panel admin hanya untuk administrator terverifikasi
• Task video/browser, spin lokal, riwayat poin, dan fitur lama tetap dipertahankan
• Panel admin 0.23.1: akses berbasis role admins, filter saldo, jadwal task, laporan custom
• Panel admin 0.23.2: blokir akun langsung tercermin di aplikasi pengguna
• Panel admin 0.23.3: perbaikan build gerbang akun
• Panel admin 0.23.4: validasi penukaran dan periode dashboard
• Panel admin 0.23.5: notifikasi admin dan grafik bonus
• Panel admin 0.23.6: validasi install aplikasi dan masa tenggang
• Panel admin 0.23.7: perbaikan ubah saldo dan klaim poin setelah task diubah/dihapus
• Panel admin 0.23.7: grafik dashboard, pembatalan transaksi, jadwal bonus
• Panel admin 0.23.8: pengajuan penukaran pengguna, validasi saldo, keamanan klaim task
• Panel admin 0.23.9: tema 3D modern disamakan dengan UI pengguna (header hero, kartu putih, nav ikon 3D, dialog Pointask).
• Panel admin 0.23.10: dashboard/home dibuat persis desain referensi (hero robot, 4 KPI 3D, grafik 2 garis, aktivitas, aksi cepat, bottom nav gelap).
• Panel admin 0.23.11: halaman Kelola Pengguna dan Kelola Task dibuat sesuai desain referensi (hero, statistik, kartu, filter, aksi, export).
• Panel admin 0.23.12: perbaikan kompilasi dan penyempurnaan aksi cepat serta navigasi bawah.
• Panel admin 0.23.13: navigasi kembali, akses modul bonus/penukaran/referral, dan sinkronisasi seluruh aksi admin.
• Panel admin 0.23.14: ikon statistik dan ikon aksi bawah diselaraskan dengan desain.
• Panel admin 0.23.15: efek 3D lebih nyata (lapisan kartu, glossy highlight, shadow berlapis, nav dan tombol timbul).
• Sinkronisasi konfigurasi admin ke aplikasi: bonus check-in, referral, minimum penukaran, nilai poin, maintenance, pengumuman, dan sakelar bonus.
• Filter kategori task mengikuti kategori buatan admin dan reward task VIP memakai multiplier dari admin.
• Panel admin 0.23.16: aksi cepat dashboard dibuat timbul dengan lapisan glossy dan bayangan berlapis.
• Panel admin 0.23.17: konfigurasi admin dimuat setelah login agar bonus, maintenance, dan pengumuman selalu sinkron.
• Panel admin 0.23.18: tombol bawah “Aplikasi” kembali ke halaman aplikasi tanpa keluar akun.
• Panel admin 0.23.19: tombol menu aplikasi diganti tombol ⚙️ Pengaturan panel admin.
• Panel admin 0.23.20: seluruh ikon emoji diganti ikon 3D penuh warna, proporsi blok/tombol statis dirapikan, dan semua font aplikasi memakai Lilita One dengan kontras warna teks disesuaikan.
• Panel admin 0.23.21: ditambahkan pull-to-refresh di seluruh halaman panel admin untuk memuat ulang data Firebase.
• Panel admin 0.23.22: perbaikan opt-in Material3 untuk pull-to-refresh.
• Panel admin 0.23.23: kirim notifikasi dalam aplikasi ke seluruh pengguna (judul opsional, isi wajib, URL opsional dengan tombol aksi) dan daftar notifikasi pengguna dengan penanda dibaca.
• Panel admin 0.23.24: semua blok/kartu memakai stroke ungu yang jelas agar tidak menyatu dengan warna background.
• PoinTask 0.23.25: daftar tugas didesain ulang sesuai gambar (aksi di samping, filter 5 kategori, statistik dan riwayat tugas), seluruh aktivitas tercatat di riwayat, notifikasi reward/admin tersimpan di pusat notifikasi, kontrol admin diperluas (reset password dan role admin), serta unit iklan AdMob diperbaiki dan diberi retry.
• PoinTask 0.23.26: tombol Riwayat Tugas di halaman task dirapikan (ikon jam, label dua baris, chevron, gradien dan bayangan) agar sesuai desain referensi.
• PoinTask 0.23.27: task video memakai embed YouTube (termasuk URL youtu.be), durasi admin dalam menit, ikon default YouTube, tanpa syarat tambahan, dan popup klaim otomatis setelah durasi tonton selesai; form video disederhanakan menjadi URL, durasi, poin, dan keterangan.
• PoinTask 0.23.28: task video yang sudah diklaim disembunyikan selama 24 jam lalu muncul kembali, task video tetap tampil sampai reward didapat, dan admin dapat menyalin ID pengguna lewat ikon copy di detail/edit pengguna.
• PoinTask 0.23.29: tombol Riwayat Tugas didesain ulang lebih bersih dan presisi, tombol aksi Mulai task memakai aset Let's Go seperti halaman Bonus.
• PoinTask 0.23.30: menambahkan blok running text simulasi penarikan saldo di bawah header Beranda (100 data, warna nama/hijau/merah, loop mulus), serta menyederhanakan form task non-video dengan ikon/thumbnail default sesuai kategori.
• PoinTask 0.23.31: teks running penarikan dipusatkan vertikal di dalam blok dan ukuran font dinaikkan agar lebih mudah dibaca.
• PoinTask 0.24.0: memperbaiki halaman task video yang blank dengan embed YouTube langsung dan pelacakan status video; menambahkan fitur USER AJAIB di Panel Admin (generator akun bot, Secret Manager Gemini, test koneksi, dashboard, izin global/per akun, aktivitas backend, batas kuota, log, dan manajemen massal).
• PoinTask 0.24.1: task offer/survey otomatis dari offer feed (10 offer), tombol AKTIFKAN/NONAKTIFKAN TASK OFFER di panel admin, dan tanpa perlu menambah task offer manual.
• PoinTask 0.24.2: pemutar video YouTube memakai YouTubePlayerView yang andal, tombol TONTON untuk memulai video, timer durasi otomatis berjalan saat video diputar, serta penanganan jeda, video berakhir, dan error embed.
• PoinTask 0.24.3: fungsi Gemini USER AJAIB memakai Interactions API v1beta (model gemini-4-hydrogen), parsing respons steps, batas token yang lebih aman, dan timeout 120 detik.
• PoinTask 0.24.4: pesan error penyimpanan API Key Gemini diperjelas saat Cloud Function belum aktif (NOT_FOUND), dengan instruksi deploy functions.
• PoinTask 0.25.0: mode gratis tanpa Cloud Functions — API Key Gemini disimpan di node admin-only `geminiSettings/current`, test koneksi langsung ke Interactions API dari aplikasi, status mode gratis ditampilkan di panel USER AJAIB, dan backend tetap kompatibel saat Blaze/Secret Manager aktif.
• PoinTask 0.25.1: panel admin penukaran poin menampilkan data rekening tujuan lengkap (bank/e-wallet, nomor rekening, atas nama) dengan tombol salin; data rekening disimpan pada permintaan penukaran dan memakai data profil pengguna sebagai cadangan.
• PoinTask 0.25.2: generator USER AJAIB punya jalur mode gratis tanpa Cloud Functions — identitas bot, profil AI, izin aktivitas, dan log admin ditulis langsung ke database dari aplikasi admin; tetap memakai Cloud Function jika tersedia.
• PoinTask 0.25.3: aktivitas USER AJAIB berjalan penuh di mode gratis — eksekusi aktivitas langsung dari aplikasi admin, izin efektif, rate limit, pemakaian token, status aktif/idle/error, dan log aktivitas ditulis ke database; Cloud Function tetap dipakai jika tersedia.
• PoinTask 0.25.4: USER AJAIB kini tercermin di daftar pengguna (profil user otomatis untuk bot baru dan bot lama), task aplikasi mendukung URL download/halaman aplikasi selain package name, serta hitung mundur task browser dan durasi install aplikasi berjalan langsung dan akurat.
• PoinTask 0.25.5: sinkronisasi USER AJAIB ke daftar pengguna berjalan otomatis saat halaman Pengguna dibuka, termasuk bot yang dibuat sebelum pembaruan ini.
• PoinTask 0.25.5: USER AJAIB berjalan otomatis tanpa klik admin — loop aktivitas saat panel admin aktif, worker latar belakang periodik, pilihan aktivitas sesuai izin, dan sakelar otomatis di pengaturan bot.
• PoinTask 0.25.6: tombol Pilih semua/Batal semua di daftar USER AJAIB, check-in memakai iklan rewarded sebelum klaim, banner AdMob di bawah Ringkasan Poin, serta riwayat penukaran memakai label PENGAJUAN PENARIKAN: PENDING/PROSES/REJECT/SELESAI tanpa teks "Penyesuaian admin".
• PoinTask 0.25.7: izin baru USER AJAIB "TASK NONTON (VIDEO/IKLAN)" agar bot dapat melakukan check-in, menonton video/iklan, dan aktivitas lain seperti pengguna nyata; tersedia di izin global, per akun, generator, dan log aktivitas.
• PoinTask 0.25.8: status penukaran memakai warna nominal PENDING hitam, PROSES kuning, REJECT merah, SELESAI/SETUJU hijau; status SETUJU dipisahkan dari PROSES dan pemotongan poin juga berjalan saat admin langsung memilih Proses/Selesai.
• PoinTask 0.25.9: audit penuh — klaim poin hanya sukses jika transaksi benar-benar tersimpan, kesempatan spin dibatasi maksimal 5, masa tenggang install aplikasi dihormati, task video dapat diulang setelah 24 jam, multiplier VIP task konsisten dengan Firebase Rules, dan saldo poin lama tidak hilang saat migrasi ke rewards.
• PoinTask 0.25.10: semua timer durasi task diperbaiki — video dihitung hanya saat benar-benar diputar dan tetap selesai saat video berakhir tepat waktu, hitung mundur batas waktu task tampil langsung di kartu, dan durasi offer/app tampil akurat; browser internal offer kini mendukung JavaScript, DOM storage, cookie pihak ketiga, popup/window.open, tautan intent/market, serta menampilkan error dan tombol muat ulang saat halaman gagal dimuat.
• PoinTask 0.25.11: task aplikasi kini memakai browser internal untuk URL download/halaman aplikasi (termasuk tombol Buka Halaman), browser offer dibuat lebih aman dengan penanganan popup/window.open terpisah, dukungan unduhan, cookie pihak ketiga, dan penanganan error agar tidak crash saat membuka offer.
• PoinTask 0.25.12: timer offer mulai saat konten halaman benar-benar tampil (bukan menunggu halaman selesai), konfigurasi browser internal dibungkus penanganan error agar kegagalan WebView tidak membuat aplikasi crash, dan URL kosong/tidak valid ditangani dengan pesan yang jelas.
• PoinTask 0.25.13: perbaiki timer video yang tidak mulai setelah tombol tonton ditekan (status PLAYING sekarang selalu mengaktifkan hitungan), dan timer offer langsung berjalan saat task dibuka tanpa menunggu halaman selesai dimuat.
• PoinTask 0.25.14: timer mundur offer sekarang memakai waktu berakhir absolut dan ditampilkan besar di header (mm:ss) sehingga terus berjalan saat halaman dimuat; timer video memakai LaunchedEffect(playing) agar langsung mulai saat status PLAYING dan berhenti saat jeda.
• PoinTask 0.25.15: tombol TONTON langsung menyalakan hitungan video dan timer tetap berjalan saat buffering/cued; hanya jeda, selesai, atau error yang menghentikan hitungan.
• PoinTask 0.25.16: perbaiki klaim offer (permission denied). Rules sekarang mengizinkan taskClaims/lastTaskId/lastTaskPoints untuk ID offer_* dengan reward 50 poin, dan ID offer disanitasi agar valid sebagai key Firebase.
• PoinTask 0.25.17: popup OTA hanya menampilkan catatan versi terbaru; riwayat lengkap dipindahkan ke CHANGELOG.md dan catatan lama tidak lagi dimuat ke popup.
• PoinTask 0.25.18: task Tonton Video harian dengan hadiah 100 poin, maksimal 50x/hari, ikon video yang sama, durasi mengikuti video, dan tanpa tombol lewati.
• PoinTask 0.25.19: popup KLAIM BONUS muncul setiap 5 menit dengan robot, hujan coin emas, dan hadiah 20–50 poin setelah tayangan selesai.
• PoinTask 0.25.20: judul task video default sekarang "TONTON VIDEO".
• PoinTask 0.25.21: judul task video dipaksa tampil tepat "TONTON VIDEO"; keterangan tidak lagi dipakai sebagai judul.
• PoinTask 0.25.22: semua judul task video sekarang tepat "TONTON VIDEO"; durasi tidak lagi ditempel ke judul.
• PoinTask 0.25.23: audit bug — judul video selalu TONTON VIDEO, task default tetap muncul saat Firebase gagal dimuat, dan task di luar jadwal tidak tampil di Beranda.
• Aturan Firebase diperketat: klaim bonus memakai waktu server dan klaim video tidak bisa memundurkan waktu klaim.
