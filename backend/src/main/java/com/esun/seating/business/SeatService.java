package com.esun.seating.business;

import com.esun.seating.presentation.dto.EmployeeDTO;
import com.esun.seating.presentation.dto.SaveSeatingRequest;
import com.esun.seating.presentation.dto.SeatDTO;

import java.util.List;

/**
 * 業務層 - 座位安排服務介面。
 */
public interface SeatService {

    /** 取得各樓層座位。 */
    List<SeatDTO> getSeatingChart();

    /** 取得所有員工。 */
    List<EmployeeDTO> getEmployees();

    /** 儲存座位安排（交由 Stored Procedure 於單一交易內完成）。 */
    void saveSeating(SaveSeatingRequest request);
}
