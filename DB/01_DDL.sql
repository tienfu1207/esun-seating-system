-- ============================================================
-- 玉山銀行 員工座位系統 - DDL
-- 資料庫：MySQL 5.7
-- 編碼：utf8mb4（支援完整中文）
-- Collation：utf8mb4_general_ci（5.7 的 utf8mb4 原生預設）
--   全庫上下統一同一個 collation，使「連線 / JSON 函式 / 資料表欄位」一致，
--   徹底避免 Stored Procedure 內字串比對時的 collation 混用錯誤（ERROR 1267）。
-- ============================================================

CREATE DATABASE IF NOT EXISTS seating
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE seating;

-- 為了可重複執行，先依外鍵相依順序移除
DROP TABLE IF EXISTS SeatChangeLog;
DROP TABLE IF EXISTS Employee;
DROP TABLE IF EXISTS SeatingChart;

-- ------------------------------------------------------------
-- 樓層座位表（定義所有實體座位）
-- ------------------------------------------------------------
CREATE TABLE SeatingChart (
    FLOOR_SEAT_SEQ INT          NOT NULL AUTO_INCREMENT COMMENT '座位序號 (PK)',
    FLOOR_NO       INT          NOT NULL                COMMENT '樓層編號',
    SEAT_NO        INT          NOT NULL                COMMENT '座位編號',
    PRIMARY KEY (FLOOR_SEAT_SEQ),
    UNIQUE KEY uk_floor_seat (FLOOR_NO, SEAT_NO)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='樓層座位表';

-- ------------------------------------------------------------
-- 員工資料表
-- FLOOR_SEAT_SEQ 為外鍵，代表該員工目前佔用的座位
-- 以 UNIQUE KEY 確保「一個座位最多只能被一位員工佔用」
-- 以 PK(EMP_ID) + 單一 FK 欄位確保「一位員工最多只能佔用一個座位」
-- ------------------------------------------------------------
CREATE TABLE Employee (
    EMP_ID         CHAR(5)      NOT NULL COMMENT '員編（固定 5 碼，PK）',
    NAME           VARCHAR(50)  NOT NULL COMMENT '員工姓名',
    EMAIL          VARCHAR(255) NULL     COMMENT '員工電子郵件',
    FLOOR_SEAT_SEQ INT          NULL     COMMENT '座位資訊（FK，NULL 代表未佔用）',
    PRIMARY KEY (EMP_ID),
    UNIQUE KEY uk_emp_seat (FLOOR_SEAT_SEQ),
    CONSTRAINT fk_emp_seat FOREIGN KEY (FLOOR_SEAT_SEQ)
        REFERENCES SeatingChart (FLOOR_SEAT_SEQ)
        ON DELETE SET NULL
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='員工資料';

-- ------------------------------------------------------------
-- 座位異動紀錄表
-- 用於展示「同時異動多個資料表」時的 Transaction 一致性
-- 每次儲存座位，會在同一交易內同時異動 Employee 與此表
-- ------------------------------------------------------------
CREATE TABLE SeatChangeLog (
    LOG_SEQ            BIGINT   NOT NULL AUTO_INCREMENT COMMENT '紀錄序號 (PK)',
    EMP_ID            CHAR(5)  NOT NULL                COMMENT '異動員工員編',
    OLD_FLOOR_SEAT_SEQ INT     NULL                    COMMENT '異動前座位序號',
    NEW_FLOOR_SEAT_SEQ INT     NULL                    COMMENT '異動後座位序號',
    CHANGED_AT        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '異動時間',
    PRIMARY KEY (LOG_SEQ),
    KEY idx_emp (EMP_ID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='座位異動紀錄';
