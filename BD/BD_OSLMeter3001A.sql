-- ##########################################################
-- RADinstruments/ LMRI-DEN-UFPE
-- Projeto: Sistema OSL Automatico  
-- Autor: Charles Nilton do Prado Oliveira
-- Data: 29/01/2025, hora: 11:27
-- Script: versão-1.0 -- 
-- ##########################################################

-- DROP database BD_osl_reader_auto;                 -- excluir banco de dados 
-- CREATE DATABASE BD_osl_reader_auto; -- criar novo banco de dados
-- USE BD_osl_reader_auto;             -- setar novo banco de dados

-- 1) tabela:
-- **********************************************************
CREATE TABLE leitoras_osl(
	id int unsigned not null auto_increment,
    reader_id varchar(20) not null,
    reader_rcf double not null,
    reader_active varchar(5) not null,
    begin_date date DEFAULT NULL,
    end_date date DEFAULT NULL,
    PRIMARY KEY (ID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

INSERT INTO leitoras_osl(
	reader_id, reader_rcf, reader_active, begin_date, end_date)
VALUES (
    '3001A01', 0.0000193, 'yes', '2025-01-25', NULL   # Numero serie - 3001A01
);
SELECT * FROM leitoras_osl;  -- exibir valores da tabela
DROP TABLE leitoras_osl;     -- exluir a tabela 

-- 2) tabela:
-- **********************************************************
CREATE TABLE ecc_dosimetros(
	id int unsigned not null auto_increment,
    dosimeter_id varchar(10) not null,
    ecc_hp10 double not null,
    ecc_hp007 double not null,
    begin_date date DEFAULT NULL,
    end_date date DEFAULT NULL,
    PRIMARY KEY (ID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

INSERT INTO ecc_dosimetros(
	dosimeter_id, ecc_hp10, ecc_hp007, begin_date, end_date)
VALUES (
     '0080019824', 1.01, 1.02, '2025-01-25', NULL),
    ('0080020470', 1.03, 1.04, '2025-01-25', NULL
);
SELECT * FROM ecc_dosimetros;  -- exibir valores da tabela
DROP TABLE ecc_dosimetros;     -- exibir valores da tabela 

-- 3) tabela:
-- **********************************************************
CREATE TABLE historico_dose(
	id int unsigned not null auto_increment,
	time_dos TIMESTAMP DEFAULT NULL,
    dosimeter_id varchar(10) not null,
    hp10_dos int unsigned not null,
    hp007_dos int unsigned not null,
    status_dos varchar(30) not null,
    PRIMARY KEY (ID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

INSERT INTO historico_dose(
	time_dos, dosimeter_id, hp10_dos, hp007_dos, status_dos)
VALUES (
	 '2025-01-20 08:24', '0080019824', 70000, 75000, 'Ready to Use'),
	('2025-02-20 08:25', '0080020470', 75000, 70000, 'Ready to Use'),
	('2025-03-20 09:25', '0080021471', 70000, 75000, 'Ready to Use'),
	('2025-04-20 10:25', '0080030570', 75000, 70000, 'Ready to Use'),
	('2025-05-20 11:25', '0080060670', 70000, 75000, 'Ready to Use'),
	('2025-06-20 12:25', '0080080470', 75000, 70000, 'Ready to Use'),
	('2025-07-20 14:25', '0080010770', 70000, 75000, 'Ready to Use'
);
SELECT * FROM historico_dose;  -- exibir valores da tabela
DROP TABLE historico_dose;     -- exluir a tabela 

-- 4) tabela:
-- **********************************************************
CREATE TABLE historico_branco(
	id int unsigned not null auto_increment,
    time_bg TIMESTAMP DEFAULT NULL,
    dosimeter_id varchar(10) not null,
    hp10_bg int unsigned not null,
    hp007_bg int unsigned not null,
    status_bg varchar(30) not null,
    PRIMARY KEY (ID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

INSERT INTO historico_branco(
	time_bg, dosimeter_id, hp10_bg, hp007_bg, status_bg)
VALUES (
      '2025-01-20 08:24', '0080019824', 2000, 2000, 'Ready to Use'),
	 ('2025-02-20 08:25', '0080020470', 3000, 2000, 'Ready to Use'),
	 ('2025-03-20 09:25', '0080021471', 2000, 3000, 'Ready to Use'),
	 ('2025-04-20 10:25', '0080030570', 3000, 1000, 'Ready to Use'),
	 ('2025-05-20 11:25', '0080060670', 1000, 5000, 'Ready to Use'),
	 ('2025-06-20 12:25', '0080080470', 3000, 3000, 'Ready to Use'),
	 ('2025-07-20 14:25', '0080010770', 3000, 2000, 'Ready to Use'
);
SELECT * FROM historico_branco;  -- exibir valores da tabela
DROP TABLE historico_branco;     -- exluir a tabela 

-- 5) tabela:
-- **********************************************************
CREATE TABLE calibracao_1mSv(
	id int unsigned not null auto_increment,
	time_liquida TIMESTAMP DEFAULT NULL,
    dosimeter_id varchar(10) not null,
    hp10_liquida int unsigned not null,
    hp007_liquida int unsigned not null,
    PRIMARY KEY (ID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

INSERT INTO calibracao_1mSv(
	time_liquida, dosimeter_id, hp10_liquida, hp007_liquida)
VALUES (
     '2025-07-11 23:24', '0080025106', 11111, 11111),
    ('2025-07-11 23:25', '0080024232', 12345, 70000),
    ('2025-06-27 12:26', '0080019824', 70000, 70000),
    ('2025-06-27 12:27', '0080019711', 70000, 70000
);
SELECT * FROM calibracao_1mSv;  -- exibir valores da tabela
DROP TABLE calibracao_1mSv;     -- exluir a tabela

SELECT dosimeter_id, hp10_liquida, hp007_liquida FROM (SELECT *, ROW_NUMBER() OVER(PARTITION BY dosimeter_id ORDER BY time_liquida DESC) AS rn FROM calibracao_1mSv) AS sub WHERE rn = 1;

SELECT AVG(hp10_liquida), AVG(hp007_liquida) FROM calibracao_1msv;
SELECT * FROM calibracao_1msv;

-- **********************************************************
SHOW TABLES;
-- SELECT * FROM historico_branco ORDER BY dosimeter_id ASC;
-- SELECT * FROM historico_branco ORDER BY dosimeter_id DESC;
-- SELECT hp10_brg FROM historico_branco WHERE dosimeter_id = 0080028053;
-- SELECT * FROM historico_branco WHERE dosimeter_id LIKE "80028%";
-- DELETE FROM historico_branco WHERE dosimeter_id = 0080020470;
-- UPDATE ecc_dosimetros SET dosimeter_id = '0080009999', ecc_hp10 = 3.99 WHERE dosimeter_id =  80009999;
-- **********************************************************