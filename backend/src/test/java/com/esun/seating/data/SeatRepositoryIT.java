package com.esun.seating.data;

import com.esun.seating.common.model.Employee;
import com.esun.seating.common.model.Seat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import javax.sql.DataSource;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 資料層整合測試（需要 Docker）。
 *
 * <p>以 Testcontainers 啟動真實的 MySQL 5.7，並掛載專案 {@code /DB} 內的
 * DDL、Stored Procedure、DML 至 {@code /docker-entrypoint-initdb.d}，
 * 與 docker-compose 部署採用<strong>完全相同</strong>的初始化流程，
 * 因此能真實驗證：
 * <ul>
 *   <li>三支 Stored Procedure 可正確執行。</li>
 *   <li>{@code sp_save_seating} 的「先清空再指派」可避免唯一鍵衝突並正確換位。</li>
 *   <li>多表異動（Employee + SeatChangeLog）於單一交易內完成。</li>
 *   <li>違反唯一鍵時 EXIT HANDLER 會 ROLLBACK，資料維持一致（交易原子性）。</li>
 * </ul>
 *
 * <p>此測試以 {@code *IT} 命名，僅在 {@code mvn verify}（Failsafe）時執行；
 * {@code mvn test} 的單元測試不需 Docker。
 */
@Testcontainers
class SeatRepositoryIT {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:5.7")
            // 與 docker-compose 部署版本一致（皆 5.7），確保整合測試與正式環境的
            // collation 行為相同；mysql:5.7 僅有 amd64 映像，故在 arm64 上以模擬執行。
            .withCreateContainerCmdModifier(cmd -> cmd.withPlatform("linux/amd64"))
            .withDatabaseName("seating")
            .withUsername("seating_app")
            .withPassword("seating_pass")
            .withCopyFileToContainer(initScript("01_DDL.sql"),
                    "/docker-entrypoint-initdb.d/01_DDL.sql")
            .withCopyFileToContainer(initScript("02_stored_procedures.sql"),
                    "/docker-entrypoint-initdb.d/02_stored_procedures.sql")
            .withCopyFileToContainer(initScript("03_DML.sql"),
                    "/docker-entrypoint-initdb.d/03_DML.sql");

    private static SeatDao seatDao;
    private static JdbcTemplate jdbc;

    private static MountableFile initScript(String name) {
        // 測試以 backend 模組目錄為工作目錄，專案 DB 指令稿位於上一層的 /DB
        String path = Paths.get("..", "DB", name).toAbsolutePath().normalize().toString();
        return MountableFile.forHostPath(path);
    }

    @BeforeAll
    static void setUp() {
        DataSource ds = buildDataSource();
        seatDao = new SeatDaoImpl(ds);
        jdbc = new JdbcTemplate(ds);
    }

    private static DataSource buildDataSource() {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        ds.setUrl(MYSQL.getJdbcUrl() + "?allowMultiQueries=false&useSSL=false&allowPublicKeyRetrieval=true");
        ds.setUsername(MYSQL.getUsername());
        ds.setPassword(MYSQL.getPassword());
        return ds;
    }

    /** 每個測試後將資料還原為初始 DML 狀態，確保測試彼此獨立。 */
    @AfterEach
    void resetData() {
        jdbc.execute("DELETE FROM SeatChangeLog");
        jdbc.execute("UPDATE Employee SET FLOOR_SEAT_SEQ = NULL");
        jdbc.update("UPDATE Employee SET FLOOR_SEAT_SEQ = 3  WHERE EMP_ID = '12006'");
        jdbc.update("UPDATE Employee SET FLOOR_SEAT_SEQ = 7  WHERE EMP_ID = '16142'");
        jdbc.update("UPDATE Employee SET FLOOR_SEAT_SEQ = 9  WHERE EMP_ID = '13040'");
        jdbc.update("UPDATE Employee SET FLOOR_SEAT_SEQ = 10 WHERE EMP_ID = '17081'");
        jdbc.update("UPDATE Employee SET FLOOR_SEAT_SEQ = 12 WHERE EMP_ID = '11221'");
        jdbc.update("UPDATE Employee SET FLOOR_SEAT_SEQ = 15 WHERE EMP_ID = '16722'");
    }

    @BeforeEach
    void ensureBaseline() {
        resetData();
    }

    // ---- 查詢 ----

    @Test
    @DisplayName("sp_get_seating_chart：回傳 16 個座位，其中 6 個已佔用且對應範例")
    void seatingChartReturnsAllSeatsWithExampleOccupancy() {
        List<Seat> seats = seatDao.getSeatingChart();

        assertThat(seats).hasSize(16);

        Map<Integer, String> occupied = seats.stream()
                .filter(s -> s.getEmpId() != null)
                .collect(Collectors.toMap(Seat::getFloorSeatSeq, Seat::getEmpId));

        assertThat(occupied).hasSize(6);
        assertThat(occupied).containsEntry(3, "12006");
        assertThat(occupied).containsEntry(7, "16142");
        assertThat(occupied).containsEntry(9, "13040");
        assertThat(occupied).containsEntry(10, "17081");
        assertThat(occupied).containsEntry(12, "11221");
        assertThat(occupied).containsEntry(15, "16722");

        // 空位的 empId 應為 null
        Seat empty = seats.stream().filter(s -> s.getFloorSeatSeq() == 1).findFirst().orElseThrow();
        assertThat(empty.getEmpId()).isNull();
    }

    @Test
    @DisplayName("sp_get_employees：回傳全部 10 位員工，含未佔位者")
    void employeesReturnsAll() {
        List<Employee> employees = seatDao.getEmployees();

        assertThat(employees).hasSize(10);
        assertThat(employees).anyMatch(e -> e.getEmpId().equals("10001") && e.getFloorSeatSeq() == null);
        assertThat(employees).anyMatch(e -> e.getEmpId().equals("12006") && e.getFloorSeatSeq() == 3);
    }

    // ---- 儲存：換位與多表交易 ----

    @Test
    @DisplayName("sp_save_seating：可重新指派座位，並寫入 SeatChangeLog")
    void saveReassignsSeatsAndLogsChanges() {
        // 將 12006 從座位 3 移到原本空著的座位 1，新增 10001 到座位 2
        String json = "[{\"empId\":\"12006\",\"floorSeatSeq\":1},"
                + "{\"empId\":\"10001\",\"floorSeatSeq\":2}]";

        seatDao.saveSeating(json);

        Map<Integer, String> occupied = seatDao.getSeatingChart().stream()
                .filter(s -> s.getEmpId() != null)
                .collect(Collectors.toMap(Seat::getFloorSeatSeq, Seat::getEmpId));

        // 只剩這兩筆指派（其餘員工被清空）
        assertThat(occupied).hasSize(2);
        assertThat(occupied).containsEntry(1, "12006");
        assertThat(occupied).containsEntry(2, "10001");

        // 多表異動：SeatChangeLog 應記錄有變動的列（含被清空者）
        Integer logCount = jdbc.queryForObject("SELECT COUNT(*) FROM SeatChangeLog", Integer.class);
        assertThat(logCount).isNotNull();
        assertThat(logCount).isGreaterThan(0);
    }

    @Test
    @DisplayName("sp_save_seating：兩兩互換座位不會違反唯一鍵（先清空再指派）")
    void saveCanSwapTwoSeats() {
        // 12006(座位3) 與 16142(座位7) 互換
        String json = "[{\"empId\":\"12006\",\"floorSeatSeq\":7},"
                + "{\"empId\":\"16142\",\"floorSeatSeq\":3}]";

        seatDao.saveSeating(json);

        Map<Integer, String> occupied = seatDao.getSeatingChart().stream()
                .filter(s -> s.getEmpId() != null)
                .collect(Collectors.toMap(Seat::getFloorSeatSeq, Seat::getEmpId));

        assertThat(occupied).containsEntry(7, "12006");
        assertThat(occupied).containsEntry(3, "16142");
    }

    @Test
    @DisplayName("sp_save_seating：空陣列代表全部清空")
    void saveEmptyClearsAll() {
        seatDao.saveSeating("[]");

        long occupiedCount = seatDao.getSeatingChart().stream()
                .filter(s -> s.getEmpId() != null)
                .count();

        assertThat(occupiedCount).isZero();
    }

    // ---- 交易原子性 ----

    @Test
    @DisplayName("sp_save_seating：違反唯一鍵時 ROLLBACK，原始座位狀態維持不變")
    void saveRollsBackOnUniqueViolation() {
        // 故意讓兩位不同員工指派到同一座位 → 觸發 UNIQUE 衝突 → ROLLBACK
        String badJson = "[{\"empId\":\"12006\",\"floorSeatSeq\":5},"
                + "{\"empId\":\"16142\",\"floorSeatSeq\":5}]";

        assertThatThrownBy(() -> seatDao.saveSeating(badJson))
                .isInstanceOf(Exception.class);

        // 交易回滾後，應維持初始的 6 筆佔位（先前的清空動作也被還原）
        Map<Integer, String> occupied = seatDao.getSeatingChart().stream()
                .filter(s -> s.getEmpId() != null)
                .collect(Collectors.toMap(Seat::getFloorSeatSeq, Seat::getEmpId));

        assertThat(occupied).hasSize(6);
        assertThat(occupied).containsEntry(3, "12006");
        assertThat(occupied).containsEntry(7, "16142");

        // 失敗的交易不應留下任何異動紀錄
        Integer logCount = jdbc.queryForObject("SELECT COUNT(*) FROM SeatChangeLog", Integer.class);
        assertThat(logCount).isZero();
    }
}
