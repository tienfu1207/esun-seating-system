package com.esun.seating.data;

import com.esun.seating.common.model.Employee;
import com.esun.seating.common.model.Seat;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Map;

/**
 * 資料層 - 座位資料存取實作。
 *
 * <p>使用 {@link SimpleJdbcCall} 呼叫 Stored Procedure，所有參數均以
 * 繫結方式傳入（PreparedStatement），因此可有效防止 SQL Injection。
 */
@Repository
public class SeatDaoImpl implements SeatDao {

    private final SimpleJdbcCall getSeatingChartCall;
    private final SimpleJdbcCall getEmployeesCall;
    private final SimpleJdbcCall saveSeatingCall;

    public SeatDaoImpl(DataSource dataSource) {
        // 關閉 metadata 自動偵測、改以顯式宣告，避免不同權限環境下取不到 routine metadata
        this.getSeatingChartCall = new SimpleJdbcCall(dataSource)
                .withProcedureName("sp_get_seating_chart")
                .withoutProcedureColumnMetaDataAccess()
                .returningResultSet("seats", new SeatRowMapper());

        this.getEmployeesCall = new SimpleJdbcCall(dataSource)
                .withProcedureName("sp_get_employees")
                .withoutProcedureColumnMetaDataAccess()
                .returningResultSet("employees", new EmployeeRowMapper());

        this.saveSeatingCall = new SimpleJdbcCall(dataSource)
                .withProcedureName("sp_save_seating")
                .withoutProcedureColumnMetaDataAccess()
                .declareParameters(new SqlParameter("p_assignments", Types.VARCHAR));
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Seat> getSeatingChart() {
        Map<String, Object> out = getSeatingChartCall.execute();
        return (List<Seat>) out.get("seats");
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Employee> getEmployees() {
        Map<String, Object> out = getEmployeesCall.execute();
        return (List<Employee>) out.get("employees");
    }

    @Override
    public void saveSeating(String assignmentsJson) {
        saveSeatingCall.execute(new MapSqlParameterSource()
                .addValue("p_assignments", assignmentsJson));
    }

    /** 將座位結果列映射為 {@link Seat}。 */
    static class SeatRowMapper implements RowMapper<Seat> {
        @Override
        public Seat mapRow(ResultSet rs, int rowNum) throws SQLException {
            Seat seat = new Seat();
            seat.setFloorSeatSeq(rs.getInt("FLOOR_SEAT_SEQ"));
            seat.setFloorNo(rs.getInt("FLOOR_NO"));
            seat.setSeatNo(rs.getInt("SEAT_NO"));
            seat.setEmpId(rs.getString("EMP_ID"));   // 空位時為 null
            seat.setEmpName(rs.getString("EMP_NAME"));
            return seat;
        }
    }

    /** 將員工結果列映射為 {@link Employee}。 */
    static class EmployeeRowMapper implements RowMapper<Employee> {
        @Override
        public Employee mapRow(ResultSet rs, int rowNum) throws SQLException {
            Employee emp = new Employee();
            emp.setEmpId(rs.getString("EMP_ID"));
            emp.setName(rs.getString("NAME"));
            emp.setEmail(rs.getString("EMAIL"));
            int seq = rs.getInt("FLOOR_SEAT_SEQ");
            emp.setFloorSeatSeq(rs.wasNull() ? null : seq);
            return emp;
        }
    }
}
