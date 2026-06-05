-- ============================================================
-- 玉山銀行 員工座位系統 - Stored Procedures
-- 所有資料存取一律透過 Stored Procedure
-- 參數皆以繫結方式傳入，杜絕 SQL Injection
-- ============================================================

USE seating;

DROP PROCEDURE IF EXISTS sp_get_seating_chart;
DROP PROCEDURE IF EXISTS sp_get_employees;
DROP PROCEDURE IF EXISTS sp_save_seating;

DELIMITER $$

-- ------------------------------------------------------------
-- 1) 取得各樓層座位（含佔用該座位的員工資訊）
--    以 LEFT JOIN 讓「空位」也會回傳（EMP_ID 為 NULL）
-- ------------------------------------------------------------
CREATE PROCEDURE sp_get_seating_chart()
BEGIN
    SELECT
        sc.FLOOR_SEAT_SEQ AS FLOOR_SEAT_SEQ,
        sc.FLOOR_NO       AS FLOOR_NO,
        sc.SEAT_NO        AS SEAT_NO,
        e.EMP_ID          AS EMP_ID,
        e.NAME            AS EMP_NAME
    FROM SeatingChart sc
    LEFT JOIN Employee e ON e.FLOOR_SEAT_SEQ = sc.FLOOR_SEAT_SEQ
    ORDER BY sc.FLOOR_NO ASC, sc.SEAT_NO ASC;
END$$

-- ------------------------------------------------------------
-- 2) 取得所有員工（提供前端下拉選單使用）
-- ------------------------------------------------------------
CREATE PROCEDURE sp_get_employees()
BEGIN
    SELECT
        EMP_ID         AS EMP_ID,
        NAME           AS NAME,
        EMAIL          AS EMAIL,
        FLOOR_SEAT_SEQ AS FLOOR_SEAT_SEQ
    FROM Employee
    ORDER BY EMP_ID ASC;
END$$

-- ------------------------------------------------------------
-- 3) 批次儲存座位安排（核心交易）
--    輸入 p_assignments 為 JSON 陣列，代表「期望的完整座位狀態」：
--      [{"empId":"12006","floorSeatSeq":3}, {"empId":"16142","floorSeatSeq":7}, ...]
--    未出現在陣列中的員工，視為未佔用任何座位。
--
--    交易步驟（全程包在同一 Transaction 內）：
--      a. 先把目前狀態快照到暫存表（供寫異動紀錄用）
--      b. 將所有員工的座位清空（避免重排時撞到 UNIQUE KEY）
--      c. 依 JSON 逐筆指派座位
--      d. 比對前後差異，將異動寫入 SeatChangeLog（多表異動）
--    任一步驟發生例外即 ROLLBACK，確保資料不錯亂。
-- ------------------------------------------------------------
CREATE PROCEDURE sp_save_seating(IN p_assignments JSON)
BEGIN
    DECLARE v_idx    INT DEFAULT 0;
    DECLARE v_len    INT DEFAULT 0;
    DECLARE v_emp_id CHAR(5);
    DECLARE v_seq    INT;

    -- 發生任何 SQL 例外即回滾並向上拋出
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    -- (a) 快照目前座位狀態
    DROP TEMPORARY TABLE IF EXISTS tmp_old_seat;
    CREATE TEMPORARY TABLE tmp_old_seat AS
        SELECT EMP_ID, FLOOR_SEAT_SEQ FROM Employee;

    -- (b) 先全部清空，避免換位時違反 UNIQUE KEY
    UPDATE Employee SET FLOOR_SEAT_SEQ = NULL;

    -- (c) 依 JSON 逐筆指派
    SET v_len = JSON_LENGTH(p_assignments);
    WHILE v_idx < v_len DO
        SET v_emp_id = JSON_UNQUOTE(
            JSON_EXTRACT(p_assignments, CONCAT('$[', v_idx, '].empId')));
        SET v_seq = CAST(
            JSON_EXTRACT(p_assignments, CONCAT('$[', v_idx, '].floorSeatSeq')) AS SIGNED);

        UPDATE Employee
           SET FLOOR_SEAT_SEQ = v_seq
         WHERE EMP_ID = v_emp_id;

        SET v_idx = v_idx + 1;
    END WHILE;

    -- (d) 寫入異動紀錄（與 Employee 同屬一筆交易，達成多表一致性）
    --     使用 <=> NULL 安全比較，找出座位真的有變動的員工
    INSERT INTO SeatChangeLog (EMP_ID, OLD_FLOOR_SEAT_SEQ, NEW_FLOOR_SEAT_SEQ)
    SELECT n.EMP_ID, o.FLOOR_SEAT_SEQ, n.FLOOR_SEAT_SEQ
    FROM Employee n
    JOIN tmp_old_seat o ON o.EMP_ID = n.EMP_ID
    WHERE NOT (n.FLOOR_SEAT_SEQ <=> o.FLOOR_SEAT_SEQ);

    DROP TEMPORARY TABLE IF EXISTS tmp_old_seat;

    COMMIT;
END$$

DELIMITER ;
