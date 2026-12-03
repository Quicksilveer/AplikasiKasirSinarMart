-- MariaDB dump 10.19  Distrib 10.4.32-MariaDB, for Win64 (AMD64)
--
-- Host: localhost    Database: sinar_mart
-- ------------------------------------------------------
-- Server version	10.4.32-MariaDB-log

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `sinar_mart`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `sinar_mart` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci */;

USE `sinar_mart`;

--
-- Table structure for table `barang`
--

DROP TABLE IF EXISTS `barang`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `barang` (
  `kode` varchar(20) NOT NULL,
  `nama` varchar(100) NOT NULL,
  `kategori` varchar(50) NOT NULL,
  `satuan` varchar(20) NOT NULL,
  `harga_beli` decimal(12,2) NOT NULL,
  `harga_jual` decimal(12,2) NOT NULL,
  `stok` int(11) NOT NULL DEFAULT 0,
  `stok_minimum` int(11) NOT NULL DEFAULT 0,
  `aktif` tinyint(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`kode`),
  CONSTRAINT `ck_barang_harga` CHECK (`harga_beli` >= 0 and `harga_jual` >= `harga_beli`),
  CONSTRAINT `ck_barang_stok` CHECK (`stok` >= 0),
  CONSTRAINT `ck_barang_stok_min` CHECK (`stok_minimum` >= 0),
  CONSTRAINT `ck_barang_aktif` CHECK (`aktif` in (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `barang`
--

LOCK TABLES `barang` WRITE;
/*!40000 ALTER TABLE `barang` DISABLE KEYS */;
INSERT INTO `barang` VALUES ('B001','Beras 5 kg','Sembako','kantong',62000.00,68000.00,38,10,1),('B002','Minyak 1 L','Sembako','botol',16000.00,18000.00,60,15,1),('B003','Teh Botol','Minuman','botol',3800.00,5000.00,116,24,1),('B004','Air Mineral 600 ml','Minuman','botol',2000.00,3000.00,32,24,1),('B005','Gula 1 kg','Sembako','kantong',14000.00,16000.00,8,12,1);
/*!40000 ALTER TABLE `barang` ENABLE KEYS */;
UNLOCK TABLES;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_general_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER tg_barang_au AFTER UPDATE ON barang
FOR EACH ROW
BEGIN
  IF NOT (OLD.harga_beli <=> NEW.harga_beli AND OLD.harga_jual <=> NEW.harga_jual) THEN
    INSERT INTO jejak_perubahan (pengguna_id, tabel, aksi, nilai_lama, nilai_baru, alasan)
    VALUES (@pengguna_id, 'barang', 'UBAH_HARGA',
            CONCAT('beli=', OLD.harga_beli, ';jual=', OLD.harga_jual),
            CONCAT('beli=', NEW.harga_beli, ';jual=', NEW.harga_jual),
            @alasan_ubah);
  END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `detail_penerimaan`
--

DROP TABLE IF EXISTS `detail_penerimaan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `detail_penerimaan` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `penerimaan_id` int(11) NOT NULL,
  `kode_barang` varchar(20) NOT NULL,
  `jumlah_faktur` int(11) NOT NULL,
  `jumlah_baik` int(11) NOT NULL,
  `jumlah_rusak` int(11) NOT NULL DEFAULT 0,
  `catatan` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_dpen_penerimaan` (`penerimaan_id`),
  KEY `fk_dpen_barang` (`kode_barang`),
  CONSTRAINT `fk_dpen_barang` FOREIGN KEY (`kode_barang`) REFERENCES `barang` (`kode`),
  CONSTRAINT `fk_dpen_penerimaan` FOREIGN KEY (`penerimaan_id`) REFERENCES `penerimaan` (`id`),
  CONSTRAINT `ck_dpen_jumlah` CHECK (`jumlah_faktur` > 0 and `jumlah_baik` >= 0 and `jumlah_rusak` >= 0 and `jumlah_baik` + `jumlah_rusak` = `jumlah_faktur`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `detail_penerimaan`
--

LOCK TABLES `detail_penerimaan` WRITE;
/*!40000 ALTER TABLE `detail_penerimaan` DISABLE KEYS */;
INSERT INTO `detail_penerimaan` VALUES (1,1,'B004',24,22,2,'2 botol penyok');
/*!40000 ALTER TABLE `detail_penerimaan` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `detail_transaksi`
--

DROP TABLE IF EXISTS `detail_transaksi`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `detail_transaksi` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `transaksi_id` int(11) NOT NULL,
  `kode_barang` varchar(20) NOT NULL,
  `jumlah` int(11) NOT NULL,
  `harga_satuan` decimal(12,2) NOT NULL,
  `harga_beli` decimal(12,2) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_dtrx_transaksi` (`transaksi_id`),
  KEY `fk_dtrx_barang` (`kode_barang`),
  CONSTRAINT `fk_dtrx_barang` FOREIGN KEY (`kode_barang`) REFERENCES `barang` (`kode`),
  CONSTRAINT `fk_dtrx_transaksi` FOREIGN KEY (`transaksi_id`) REFERENCES `transaksi` (`id`),
  CONSTRAINT `ck_dtrx_jumlah` CHECK (`jumlah` > 0),
  CONSTRAINT `ck_dtrx_harga` CHECK (`harga_satuan` >= 0 and `harga_beli` >= 0)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `detail_transaksi`
--

LOCK TABLES `detail_transaksi` WRITE;
/*!40000 ALTER TABLE `detail_transaksi` DISABLE KEYS */;
INSERT INTO `detail_transaksi` VALUES (1,1,'B001',1,68000.00,62000.00),(2,1,'B002',2,18000.00,16000.00),(3,1,'B003',3,5000.00,3800.00),(4,2,'B001',1,68000.00,62000.00),(5,2,'B002',2,18000.00,16000.00),(6,2,'B003',3,5000.00,3800.00),(7,3,'B001',2,68000.00,62000.00),(8,4,'B003',4,5000.00,3800.00);
/*!40000 ALTER TABLE `detail_transaksi` ENABLE KEYS */;
UNLOCK TABLES;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8 */ ;
/*!50003 SET character_set_results = utf8 */ ;
/*!50003 SET collation_connection  = utf8_general_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER tg_detail_transaksi_bi BEFORE INSERT ON detail_transaksi
FOR EACH ROW
BEGIN
  DECLARE v_stok INT DEFAULT NULL;
  DECLARE v_aktif TINYINT DEFAULT NULL;
  DECLARE v_pesan VARCHAR(255);

  SELECT stok, aktif INTO v_stok, v_aktif
    FROM barang WHERE kode = NEW.kode_barang
    FOR UPDATE;

  IF v_stok IS NULL THEN
    SET v_pesan = CONCAT('Barang ', NEW.kode_barang, ' tidak ditemukan');
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_pesan;
  END IF;
  IF v_aktif = 0 THEN
    SET v_pesan = CONCAT('Barang ', NEW.kode_barang, ' sudah nonaktif dan tidak dapat dijual');
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_pesan;
  END IF;
  IF NEW.jumlah IS NULL OR NEW.jumlah <= 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Jumlah barang harus lebih dari 0';
  END IF;
  IF v_stok < NEW.jumlah THEN
    SET v_pesan = CONCAT('Stok barang ', NEW.kode_barang, ' tidak mencukupi: sisa ',
                         v_stok, ', diminta ', NEW.jumlah);
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_pesan;
  END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8 */ ;
/*!50003 SET character_set_results = utf8 */ ;
/*!50003 SET collation_connection  = utf8_general_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER tg_detail_transaksi_ai AFTER INSERT ON detail_transaksi
FOR EACH ROW
BEGIN
  UPDATE barang SET stok = stok - NEW.jumlah WHERE kode = NEW.kode_barang;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `jejak_perubahan`
--

DROP TABLE IF EXISTS `jejak_perubahan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `jejak_perubahan` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `waktu` datetime NOT NULL DEFAULT current_timestamp(),
  `pengguna_id` int(11) DEFAULT NULL,
  `tabel` varchar(50) NOT NULL,
  `aksi` varchar(50) NOT NULL,
  `nilai_lama` text DEFAULT NULL,
  `nilai_baru` text DEFAULT NULL,
  `alasan` text DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_jejak_pengguna` (`pengguna_id`),
  KEY `idx_jejak_tabel_waktu` (`tabel`,`waktu`),
  CONSTRAINT `fk_jejak_pengguna` FOREIGN KEY (`pengguna_id`) REFERENCES `pengguna` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `jejak_perubahan`
--

LOCK TABLES `jejak_perubahan` WRITE;
/*!40000 ALTER TABLE `jejak_perubahan` DISABLE KEYS */;
INSERT INTO `jejak_perubahan` VALUES (1,'2026-12-02 16:49:49',1,'transaksi','TANDAI_DUPLIKAT','status=lunas','status=diduga_duplikat','Q4: identik dengan TRX-20261205-0007 (selisih 60 detik, tanpa kunci_idempoten)'),(2,'2026-12-02 16:49:49',1,'barang','TAMBAH_STOK','kode=B004;stok=10','kode=B004;stok=32','Verifikasi penerimaan FKT-20261205-001: +22 baik, 2 rusak tidak masuk stok');
/*!40000 ALTER TABLE `jejak_perubahan` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `pemasok`
--

DROP TABLE IF EXISTS `pemasok`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `pemasok` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `nama` varchar(100) NOT NULL,
  `kontak` varchar(50) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `pemasok`
--

LOCK TABLES `pemasok` WRITE;
/*!40000 ALTER TABLE `pemasok` DISABLE KEYS */;
INSERT INTO `pemasok` VALUES (1,'CV Tirta Makmur','0812-0000-0001');
/*!40000 ALTER TABLE `pemasok` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `penerimaan`
--

DROP TABLE IF EXISTS `penerimaan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `penerimaan` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `no_faktur` varchar(50) NOT NULL,
  `pemasok_id` int(11) NOT NULL,
  `tanggal` date NOT NULL,
  `status_verifikasi` enum('menunggu','disetujui','ditolak') NOT NULL DEFAULT 'menunggu',
  `status_bayar` enum('tunai','utang') NOT NULL DEFAULT 'tunai',
  `jatuh_tempo` date DEFAULT NULL,
  `dibuat_oleh` int(11) NOT NULL,
  `diverifikasi_oleh` int(11) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_penerimaan_no_faktur` (`no_faktur`),
  KEY `fk_penerimaan_pemasok` (`pemasok_id`),
  KEY `fk_penerimaan_pembuat` (`dibuat_oleh`),
  KEY `fk_penerimaan_verif` (`diverifikasi_oleh`),
  CONSTRAINT `fk_penerimaan_pemasok` FOREIGN KEY (`pemasok_id`) REFERENCES `pemasok` (`id`),
  CONSTRAINT `fk_penerimaan_pembuat` FOREIGN KEY (`dibuat_oleh`) REFERENCES `pengguna` (`id`),
  CONSTRAINT `fk_penerimaan_verif` FOREIGN KEY (`diverifikasi_oleh`) REFERENCES `pengguna` (`id`),
  CONSTRAINT `ck_penerimaan_tempo` CHECK (`jatuh_tempo` is null or `jatuh_tempo` >= `tanggal`),
  CONSTRAINT `ck_penerimaan_utang` CHECK (`status_bayar` <> 'utang' or `jatuh_tempo` is not null)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `penerimaan`
--

LOCK TABLES `penerimaan` WRITE;
/*!40000 ALTER TABLE `penerimaan` DISABLE KEYS */;
INSERT INTO `penerimaan` VALUES (1,'FKT-20261205-001',1,'2026-12-05','disetujui','utang','2026-12-19',3,1);
/*!40000 ALTER TABLE `penerimaan` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `pengguna`
--

DROP TABLE IF EXISTS `pengguna`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `pengguna` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `nama` varchar(100) NOT NULL,
  `username` varchar(50) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `peran` enum('pemilik','kasir','admin_gudang') NOT NULL,
  `aktif` tinyint(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_pengguna_username` (`username`),
  CONSTRAINT `ck_pengguna_aktif` CHECK (`aktif` in (0,1))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `pengguna`
--

LOCK TABLES `pengguna` WRITE;
/*!40000 ALTER TABLE `pengguna` DISABLE KEYS */;
INSERT INTO `pengguna` VALUES (1,'Pemilik','pemilik','ce6a7ecb9ee3c6d2b1c1d77fca97eb3afcd8aa8e226dfb2b71895c33a9888c97','pemilik',1),(2,'Rina','rina','ce6a7ecb9ee3c6d2b1c1d77fca97eb3afcd8aa8e226dfb2b71895c33a9888c97','kasir',1),(3,'Admin Gudang','admin_gudang','ce6a7ecb9ee3c6d2b1c1d77fca97eb3afcd8aa8e226dfb2b71895c33a9888c97','admin_gudang',1);
/*!40000 ALTER TABLE `pengguna` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `retur`
--

DROP TABLE IF EXISTS `retur`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `retur` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `no_retur` varchar(30) NOT NULL,
  `transaksi_id` int(11) NOT NULL,
  `kode_barang` varchar(20) NOT NULL,
  `jumlah` int(11) NOT NULL,
  `alasan` varchar(255) NOT NULL,
  `tindakan` enum('uang_kembali','tukar_barang') NOT NULL,
  `layak_jual` tinyint(1) NOT NULL DEFAULT 0,
  `status` enum('menunggu','disetujui','ditolak') NOT NULL DEFAULT 'menunggu',
  `disetujui_oleh` int(11) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_retur_no` (`no_retur`),
  KEY `fk_retur_transaksi` (`transaksi_id`),
  KEY `fk_retur_barang` (`kode_barang`),
  KEY `fk_retur_penyetuju` (`disetujui_oleh`),
  CONSTRAINT `fk_retur_barang` FOREIGN KEY (`kode_barang`) REFERENCES `barang` (`kode`),
  CONSTRAINT `fk_retur_penyetuju` FOREIGN KEY (`disetujui_oleh`) REFERENCES `pengguna` (`id`),
  CONSTRAINT `fk_retur_transaksi` FOREIGN KEY (`transaksi_id`) REFERENCES `transaksi` (`id`),
  CONSTRAINT `ck_retur_jumlah` CHECK (`jumlah` > 0),
  CONSTRAINT `ck_retur_layak` CHECK (`layak_jual` in (0,1))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `retur`
--

LOCK TABLES `retur` WRITE;
/*!40000 ALTER TABLE `retur` DISABLE KEYS */;
INSERT INTO `retur` VALUES (1,'RTR-20261206-0001',1,'B003',1,'Botol bocor','uang_kembali',0,'menunggu',NULL);
/*!40000 ALTER TABLE `retur` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `shift`
--

DROP TABLE IF EXISTS `shift`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `shift` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `kasir_id` int(11) NOT NULL,
  `waktu_buka` datetime NOT NULL,
  `waktu_tutup` datetime DEFAULT NULL,
  `modal_awal` decimal(12,2) NOT NULL,
  `uang_fisik` decimal(12,2) DEFAULT NULL,
  `selisih` decimal(12,2) DEFAULT NULL,
  `terkunci` tinyint(1) NOT NULL DEFAULT 0,
  `catatan_klarifikasi` text DEFAULT NULL,
  `kasir_shift_terbuka` int(11) GENERATED ALWAYS AS (if(`waktu_tutup` is null,`kasir_id`,NULL)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_shift_satu_terbuka` (`kasir_shift_terbuka`),
  KEY `fk_shift_kasir` (`kasir_id`),
  CONSTRAINT `fk_shift_kasir` FOREIGN KEY (`kasir_id`) REFERENCES `pengguna` (`id`),
  CONSTRAINT `ck_shift_modal` CHECK (`modal_awal` >= 0),
  CONSTRAINT `ck_shift_fisik` CHECK (`uang_fisik` is null or `uang_fisik` >= 0),
  CONSTRAINT `ck_shift_waktu` CHECK (`waktu_tutup` is null or `waktu_tutup` >= `waktu_buka`),
  CONSTRAINT `ck_shift_kunci` CHECK (`terkunci` in (0,1))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `shift`
--

LOCK TABLES `shift` WRITE;
/*!40000 ALTER TABLE `shift` DISABLE KEYS */;
INSERT INTO `shift` VALUES (1,2,'2026-12-05 07:00:00','2026-12-05 14:00:00',200000.00,308050.00,-5000.00,1,'Catatan laci: \"ambil Rp5.000\" tanpa waktu, tujuan, dan persetujuan pemilik',NULL),(2,2,'2026-12-06 07:00:00',NULL,150000.00,NULL,NULL,0,NULL,2);
/*!40000 ALTER TABLE `shift` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `transaksi`
--

DROP TABLE IF EXISTS `transaksi`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `transaksi` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `no_transaksi` varchar(30) NOT NULL,
  `kunci_idempoten` varchar(100) DEFAULT NULL,
  `shift_id` int(11) NOT NULL,
  `waktu` datetime NOT NULL,
  `subtotal` decimal(12,2) NOT NULL,
  `diskon` decimal(12,2) NOT NULL DEFAULT 0.00,
  `total` decimal(12,2) NOT NULL,
  `metode_bayar` enum('tunai','qris','transfer') NOT NULL,
  `nominal_bayar` decimal(12,2) NOT NULL,
  `kembalian` decimal(12,2) NOT NULL DEFAULT 0.00,
  `status` enum('lunas','diduga_duplikat') NOT NULL DEFAULT 'lunas',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_transaksi_no` (`no_transaksi`),
  UNIQUE KEY `uq_transaksi_kunci` (`kunci_idempoten`),
  KEY `fk_transaksi_shift` (`shift_id`),
  CONSTRAINT `fk_transaksi_shift` FOREIGN KEY (`shift_id`) REFERENCES `shift` (`id`),
  CONSTRAINT `ck_transaksi_nilai` CHECK (`subtotal` >= 0 and `diskon` >= 0 and `diskon` <= `subtotal` and `total` = `subtotal` - `diskon`),
  CONSTRAINT `ck_transaksi_bayar` CHECK (`nominal_bayar` >= `total`),
  CONSTRAINT `ck_transaksi_kembali` CHECK (`kembalian` = `nominal_bayar` - `total`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `transaksi`
--

LOCK TABLES `transaksi` WRITE;
/*!40000 ALTER TABLE `transaksi` DISABLE KEYS */;
INSERT INTO `transaksi` VALUES (1,'TRX-20261205-0007','KUNCI-RINA-0007',1,'2026-12-05 09:41:00',119000.00,5950.00,113050.00,'tunai',120000.00,6950.00,'lunas'),(2,'TRX-20261205-0008',NULL,1,'2026-12-05 09:42:00',119000.00,5950.00,113050.00,'tunai',120000.00,6950.00,'diduga_duplikat'),(3,'TRX-20261206-0001','KUNCI-UJI-001',2,'2026-12-06 08:15:00',136000.00,6800.00,129200.00,'tunai',130000.00,800.00,'lunas'),(4,'TRX-20261206-0002','KUNCI-UJI-004',2,'2026-12-06 09:10:00',20000.00,0.00,20000.00,'tunai',25000.00,5000.00,'lunas');
/*!40000 ALTER TABLE `transaksi` ENABLE KEYS */;
UNLOCK TABLES;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_general_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER tg_transaksi_bu BEFORE UPDATE ON transaksi
FOR EACH ROW
BEGIN
  IF NOT (OLD.status = 'lunas' AND NEW.status = 'diduga_duplikat'
          AND NEW.no_transaksi <=> OLD.no_transaksi
          AND NEW.kunci_idempoten <=> OLD.kunci_idempoten
          AND NEW.shift_id <=> OLD.shift_id
          AND NEW.waktu <=> OLD.waktu
          AND NEW.subtotal <=> OLD.subtotal
          AND NEW.diskon <=> OLD.diskon
          AND NEW.total <=> OLD.total
          AND NEW.metode_bayar <=> OLD.metode_bayar
          AND NEW.nominal_bayar <=> OLD.nominal_bayar
          AND NEW.kembalian <=> OLD.kembalian) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Transaksi lunas tidak boleh diubah; koreksi melalui retur';
  END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_general_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER tg_transaksi_bd BEFORE DELETE ON transaksi
FOR EACH ROW
BEGIN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Transaksi tidak boleh dihapus';
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Dumping routines for database 'sinar_mart'
--
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_hitung_diskon` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8 */ ;
/*!50003 SET character_set_results = utf8 */ ;
/*!50003 SET collation_connection  = utf8_general_ci */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_hitung_diskon`(p_subtotal DECIMAL(12,2)) RETURNS decimal(12,2)
    NO SQL
    DETERMINISTIC
BEGIN
  IF p_subtotal IS NULL OR p_subtotal <= 100000 THEN
    RETURN 0;
  END IF;
  RETURN ROUND(p_subtotal * 0.05, 2);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_simpan_transaksi` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8 */ ;
/*!50003 SET character_set_results = utf8 */ ;
/*!50003 SET collation_connection  = utf8_general_ci */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_simpan_transaksi`(
  IN p_kunci         VARCHAR(100),
  IN p_shift_id      INT,
  IN p_kode_barang   VARCHAR(20),
  IN p_jumlah        INT,
  IN p_nominal_bayar DECIMAL(12,2),
  IN p_waktu         DATETIME)
proc: BEGIN
  DECLARE v_id_lama      INT DEFAULT NULL;
  DECLARE v_shift_buka   INT DEFAULT 0;
  DECLARE v_harga_jual   DECIMAL(12,2) DEFAULT NULL;
  DECLARE v_harga_beli   DECIMAL(12,2) DEFAULT NULL;
  DECLARE v_subtotal, v_diskon, v_total, v_kembalian DECIMAL(12,2);
  DECLARE v_prefix       VARCHAR(20);
  DECLARE v_urut         INT;
  DECLARE v_no_transaksi VARCHAR(30);
  DECLARE v_id_baru      INT;

  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  IF p_kunci IS NULL OR TRIM(p_kunci) = '' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Kunci idempoten wajib diisi';
  END IF;

  
  SELECT id INTO v_id_lama FROM transaksi WHERE kunci_idempoten = p_kunci;
  IF v_id_lama IS NOT NULL THEN
    SELECT 'SUDAH_ADA' AS hasil, t.id, t.no_transaksi, t.kunci_idempoten, t.shift_id, t.waktu,
           t.subtotal, t.diskon, t.total, t.metode_bayar, t.nominal_bayar, t.kembalian, t.status
      FROM transaksi t WHERE t.id = v_id_lama;
    LEAVE proc;
  END IF;

  IF p_jumlah IS NULL OR p_jumlah <= 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Jumlah barang harus lebih dari 0';
  END IF;
  IF p_waktu IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Waktu transaksi wajib diisi';
  END IF;

  START TRANSACTION;

  
  SELECT COUNT(*) INTO v_shift_buka FROM shift
   WHERE id = p_shift_id AND waktu_tutup IS NULL AND terkunci = 0
   FOR UPDATE;
  IF v_shift_buka = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Shift tidak ditemukan atau sudah ditutup';
  END IF;

  
  SELECT harga_jual, harga_beli INTO v_harga_jual, v_harga_beli
    FROM barang WHERE kode = p_kode_barang AND aktif = 1;
  IF v_harga_jual IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Barang tidak ditemukan atau nonaktif';
  END IF;

  
  SET v_subtotal  = v_harga_jual * p_jumlah;
  SET v_diskon    = fn_hitung_diskon(v_subtotal);
  SET v_total     = v_subtotal - v_diskon;
  IF p_nominal_bayar IS NULL OR p_nominal_bayar < v_total THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Pembayaran tunai kurang dari total belanja';
  END IF;
  SET v_kembalian = p_nominal_bayar - v_total;

  
  SET v_prefix = CONCAT('TRX-', DATE_FORMAT(p_waktu, '%Y%m%d'), '-');
  SELECT COALESCE(MAX(CAST(SUBSTRING(no_transaksi, CHAR_LENGTH(v_prefix) + 1) AS UNSIGNED)), 0) + 1
    INTO v_urut
    FROM transaksi
   WHERE no_transaksi LIKE CONCAT(v_prefix, '%')
   FOR UPDATE;
  SET v_no_transaksi = CONCAT(v_prefix, LPAD(v_urut, 4, '0'));

  
  INSERT INTO transaksi (no_transaksi, kunci_idempoten, shift_id, waktu, subtotal, diskon, total,
                         metode_bayar, nominal_bayar, kembalian, status)
  VALUES (v_no_transaksi, p_kunci, p_shift_id, p_waktu, v_subtotal, v_diskon, v_total,
          'tunai', p_nominal_bayar, v_kembalian, 'lunas');
  SET v_id_baru = LAST_INSERT_ID();

  
  INSERT INTO detail_transaksi (transaksi_id, kode_barang, jumlah, harga_satuan, harga_beli)
  VALUES (v_id_baru, p_kode_barang, p_jumlah, v_harga_jual, v_harga_beli);

  COMMIT;

  SELECT 'BARU' AS hasil, t.id, t.no_transaksi, t.kunci_idempoten, t.shift_id, t.waktu,
         t.subtotal, t.diskon, t.total, t.metode_bayar, t.nominal_bayar, t.kembalian, t.status
    FROM transaksi t WHERE t.id = v_id_baru;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_tutup_shift` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_general_ci */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_tutup_shift`(IN p_shift_id INT, IN p_uang_fisik DECIMAL(12,2), IN p_waktu_tutup DATETIME)
BEGIN
  DECLARE v_modal, v_tunai, v_seharusnya, v_selisih DECIMAL(12,2);
  DECLARE v_buka INT;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  SET v_buka = (SELECT COUNT(*) FROM shift WHERE id = p_shift_id AND waktu_tutup IS NULL AND terkunci = 0);
  IF v_buka = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Shift tidak ditemukan atau sudah ditutup';
  END IF;
  START TRANSACTION;
  SET v_modal = (SELECT modal_awal FROM shift WHERE id = p_shift_id);
  SET v_tunai = (SELECT COALESCE(SUM(total), 0) FROM transaksi
                  WHERE shift_id = p_shift_id AND metode_bayar = 'tunai' AND status = 'lunas');
  SET v_seharusnya = v_modal + v_tunai;
  SET v_selisih = p_uang_fisik - v_seharusnya;
  UPDATE shift SET waktu_tutup = p_waktu_tutup, uang_fisik = p_uang_fisik, selisih = v_selisih, terkunci = 1
   WHERE id = p_shift_id;
  COMMIT;
  SELECT p_shift_id AS shift_id, v_modal AS modal_awal, v_tunai AS penjualan_tunai,
         v_seharusnya AS uang_seharusnya, p_uang_fisik AS uang_fisik, v_selisih AS selisih;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,NO_ENGINE_SUBSTITUTION' */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_verifikasi_penerimaan` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8 */ ;
/*!50003 SET character_set_results = utf8 */ ;
/*!50003 SET collation_connection  = utf8_general_ci */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_verifikasi_penerimaan`(
  IN p_penerimaan_id INT,
  IN p_pengguna_id   INT,
  IN p_setuju        TINYINT)
BEGIN
  DECLARE v_pemilik INT DEFAULT 0;
  DECLARE v_status  VARCHAR(20) DEFAULT NULL;
  DECLARE v_faktur  VARCHAR(50);

  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  SELECT COUNT(*) INTO v_pemilik FROM pengguna
   WHERE id = p_pengguna_id AND peran = 'pemilik' AND aktif = 1;
  IF v_pemilik = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Hanya pengguna berperan pemilik yang boleh memverifikasi penerimaan';
  END IF;
  IF p_setuju IS NULL OR p_setuju NOT IN (0,1) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Parameter p_setuju harus 1 (setuju) atau 0 (tolak)';
  END IF;

  START TRANSACTION;

  SELECT status_verifikasi, no_faktur INTO v_status, v_faktur
    FROM penerimaan WHERE id = p_penerimaan_id
    FOR UPDATE;
  IF v_status IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Penerimaan tidak ditemukan';
  END IF;
  IF v_status <> 'menunggu' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Penerimaan sudah diverifikasi sebelumnya';
  END IF;

  IF p_setuju = 1 THEN
    
    INSERT INTO jejak_perubahan (pengguna_id, tabel, aksi, nilai_lama, nilai_baru, alasan)
    SELECT p_pengguna_id, 'barang', 'TAMBAH_STOK',
           CONCAT('kode=', b.kode, ';stok=', b.stok),
           CONCAT('kode=', b.kode, ';stok=', b.stok + d.total_baik),
           CONCAT('Verifikasi penerimaan ', v_faktur, ': +', d.total_baik, ' baik, ',
                  d.total_rusak, ' rusak tidak masuk stok')
      FROM barang b
      JOIN (SELECT kode_barang, SUM(jumlah_baik) AS total_baik, SUM(jumlah_rusak) AS total_rusak
              FROM detail_penerimaan WHERE penerimaan_id = p_penerimaan_id
             GROUP BY kode_barang) d ON d.kode_barang = b.kode;

    
    UPDATE barang b
      JOIN (SELECT kode_barang, SUM(jumlah_baik) AS total_baik
              FROM detail_penerimaan WHERE penerimaan_id = p_penerimaan_id
             GROUP BY kode_barang) d ON d.kode_barang = b.kode
       SET b.stok = b.stok + d.total_baik;

    UPDATE penerimaan
       SET status_verifikasi = 'disetujui', diverifikasi_oleh = p_pengguna_id
     WHERE id = p_penerimaan_id;
  ELSE
    UPDATE penerimaan
       SET status_verifikasi = 'ditolak', diverifikasi_oleh = p_pengguna_id
     WHERE id = p_penerimaan_id;

    INSERT INTO jejak_perubahan (pengguna_id, tabel, aksi, nilai_lama, nilai_baru, alasan)
    VALUES (p_pengguna_id, 'penerimaan', 'TOLAK_PENERIMAAN',
            'status=menunggu', 'status=ditolak',
            CONCAT('Penerimaan ', v_faktur, ' ditolak; stok tidak berubah'));
  END IF;

  COMMIT;

  SELECT p.id, p.no_faktur, p.status_verifikasi, p.diverifikasi_oleh,
         d.kode_barang, d.jumlah_faktur, d.jumlah_baik, d.jumlah_rusak, b.stok AS stok_sekarang
    FROM penerimaan p
    JOIN detail_penerimaan d ON d.penerimaan_id = p.id
    JOIN barang b ON b.kode = d.kode_barang
   WHERE p.id = p_penerimaan_id;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-03  9:02:28
