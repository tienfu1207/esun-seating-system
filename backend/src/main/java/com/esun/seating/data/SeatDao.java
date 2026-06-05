package com.esun.seating.data;

import com.esun.seating.common.model.Employee;
import com.esun.seating.common.model.Seat;

import java.util.List;

/**
 * 資料層 - 座位資料存取介面。
 * 所有方法皆對應一支 Stored Procedure。
 */
public interface SeatDao {

    /** 取得所有座位（含佔用員工）。 */
    List<Seat> getSeatingChart();

    /** 取得所有員工。 */
    List<Employee> getEmployees();

    /**
     * 批次儲存座位安排。
     *
     * @param assignmentsJson 期望的完整座位狀態 JSON 陣列字串
     */
    void saveSeating(String assignmentsJson);
}
