-- Benchmark baseado em BD_OSLMeter3001A.sql (nesta pasta)
-- MySQL 8.0 | 100.000 registros no total
-- Usa um schema separado para não apagar o banco real do sistema.

CREATE DATABASE IF NOT EXISTS BD_osl_benchmark
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE BD_osl_benchmark;

DROP TABLE IF EXISTS calibracao_1mSv;
DROP TABLE IF EXISTS historico_branco;
DROP TABLE IF EXISTS historico_dose;
DROP TABLE IF EXISTS ecc_dosimetros;
DROP TABLE IF EXISTS leitoras_osl;

CREATE TABLE leitoras_osl (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    reader_id VARCHAR(20) NOT NULL,
    reader_rcf DOUBLE NOT NULL,
    reader_active VARCHAR(5) NOT NULL,
    begin_date DATE DEFAULT NULL,
    end_date DATE DEFAULT NULL,
    PRIMARY KEY (id), INDEX idx_reader_id (reader_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ecc_dosimetros (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    dosimeter_id VARCHAR(10) NOT NULL,
    ecc_hp10 DOUBLE NOT NULL,
    ecc_hp007 DOUBLE NOT NULL,
    begin_date DATE DEFAULT NULL,
    end_date DATE DEFAULT NULL,
    PRIMARY KEY (id), INDEX idx_ecc_dosimeter (dosimeter_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE historico_dose (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    time_dos TIMESTAMP NULL DEFAULT NULL,
    dosimeter_id VARCHAR(10) NOT NULL,
    hp10_dos INT UNSIGNED NOT NULL,
    hp007_dos INT UNSIGNED NOT NULL,
    status_dos VARCHAR(30) NOT NULL,
    PRIMARY KEY (id), INDEX idx_dose_dosimeter_time (dosimeter_id, time_dos)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE historico_branco (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    time_bg TIMESTAMP NULL DEFAULT NULL,
    dosimeter_id VARCHAR(10) NOT NULL,
    hp10_bg INT UNSIGNED NOT NULL,
    hp007_bg INT UNSIGNED NOT NULL,
    status_bg VARCHAR(30) NOT NULL,
    PRIMARY KEY (id), INDEX idx_branco_dosimeter_time (dosimeter_id, time_bg)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE calibracao_1mSv (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT,
    time_liquida TIMESTAMP NULL DEFAULT NULL,
    dosimeter_id VARCHAR(10) NOT NULL,
    hp10_liquida INT UNSIGNED NOT NULL,
    hp007_liquida INT UNSIGNED NOT NULL,
    PRIMARY KEY (id), INDEX idx_calibracao_dosimeter_time (dosimeter_id, time_liquida)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET SESSION cte_max_recursion_depth = 1000000;

-- 100 leitoras e 100 dosímetros: equipamentos do domínio OSL.
INSERT INTO leitoras_osl (reader_id, reader_rcf, reader_active, begin_date, end_date)
WITH RECURSIVE s AS (SELECT 1 n UNION ALL SELECT n + 1 FROM s WHERE n < 100)
SELECT CONCAT('3001A', LPAD(n, 3, '0')), 0.0000193 + n / 1000000000,
       'yes', '2025-01-25', NULL FROM s;

INSERT INTO ecc_dosimetros (dosimeter_id, ecc_hp10, ecc_hp007, begin_date, end_date)
WITH RECURSIVE s AS (SELECT 1 n UNION ALL SELECT n + 1 FROM s WHERE n < 100)
SELECT LPAD(80019824 + n, 10, '0'), 0.95 + MOD(n, 20) / 100,
       0.96 + MOD(n, 20) / 100, '2025-01-25', NULL FROM s;

-- Total do benchmark: 100 + 100 + 33.200 + 33.300 + 33.300 = 100.000.
INSERT INTO historico_dose (time_dos, dosimeter_id, hp10_dos, hp007_dos, status_dos)
WITH RECURSIVE s AS (SELECT 1 n UNION ALL SELECT n + 1 FROM s WHERE n < 33200)
SELECT TIMESTAMPADD(MINUTE, n, '2025-01-20 08:24:00'),
       LPAD(80019824 + MOD(n - 1, 100), 10, '0'),
       70000 + MOD(n, 5000), 75000 + MOD(n, 5000), 'Ready to Use' FROM s;

INSERT INTO historico_branco (time_bg, dosimeter_id, hp10_bg, hp007_bg, status_bg)
WITH RECURSIVE s AS (SELECT 1 n UNION ALL SELECT n + 1 FROM s WHERE n < 33300)
SELECT TIMESTAMPADD(MINUTE, n, '2025-01-20 08:24:00'),
       LPAD(80019824 + MOD(n - 1, 100), 10, '0'),
       1000 + MOD(n, 4000), 1000 + MOD(n * 2, 4000), 'Ready to Use' FROM s;

INSERT INTO calibracao_1mSv (time_liquida, dosimeter_id, hp10_liquida, hp007_liquida)
WITH RECURSIVE s AS (SELECT 1 n UNION ALL SELECT n + 1 FROM s WHERE n < 33300)
SELECT TIMESTAMPADD(MINUTE, n, '2025-06-27 12:26:00'),
       LPAD(80019824 + MOD(n - 1, 100), 10, '0'),
       11111 + MOD(n, 60000), 11111 + MOD(n * 3, 60000) FROM s;

-- Conferência da quantidade por tabela e do espaço ocupado.
SELECT 'leitoras_osl' tabela, COUNT(*) registros FROM leitoras_osl
UNION ALL SELECT 'ecc_dosimetros', COUNT(*) FROM ecc_dosimetros
UNION ALL SELECT 'historico_dose', COUNT(*) FROM historico_dose
UNION ALL SELECT 'historico_branco', COUNT(*) FROM historico_branco
UNION ALL SELECT 'calibracao_1mSv', COUNT(*) FROM calibracao_1mSv;

SELECT table_schema AS banco, table_name AS tabela,
       table_rows AS registros_aproximados,
       ROUND(data_length / 1024 / 1024, 2) AS dados_mb,
       ROUND(index_length / 1024 / 1024, 2) AS indices_mb,
       ROUND((data_length + index_length) / 1024 / 1024, 2) AS tamanho_total_mb
FROM information_schema.tables
WHERE table_schema = 'BD_osl_benchmark'
ORDER BY table_name;

SELECT ROUND(SUM(data_length + index_length) / 1024 / 1024, 2)
       AS tamanho_total_banco_mb
FROM information_schema.tables
WHERE table_schema = 'BD_osl_benchmark';
