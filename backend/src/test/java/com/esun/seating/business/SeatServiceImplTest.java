package com.esun.seating.business;

import com.esun.seating.common.BusinessException;
import com.esun.seating.common.model.Employee;
import com.esun.seating.common.model.Seat;
import com.esun.seating.data.SeatDao;
import com.esun.seating.presentation.dto.EmployeeDTO;
import com.esun.seating.presentation.dto.SaveSeatingRequest;
import com.esun.seating.presentation.dto.SeatAssignmentDTO;
import com.esun.seating.presentation.dto.SeatDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 業務層 - {@link SeatServiceImpl} 單元測試。
 *
 * <p>以 Mockito 模擬資料層，專注驗證業務規則與資料轉換，不依賴資料庫。
 */
@ExtendWith(MockitoExtension.class)
class SeatServiceImplTest {

    @Mock
    private SeatDao seatDao;

    @InjectMocks
    private SeatServiceImpl service;

    private final ObjectMapper mapper = new ObjectMapper();

    // ---- 查詢與轉換 ----

    @Test
    @DisplayName("getSeatingChart：有員工的座位 occupied=true、空位 occupied=false")
    void getSeatingChartMapsOccupiedFlag() {
        Seat occupied = newSeat(3, 1, 3, "12006", "王小明");
        Seat empty = newSeat(4, 1, 4, null, null);
        when(seatDao.getSeatingChart()).thenReturn(List.of(occupied, empty));

        List<SeatDTO> result = service.getSeatingChart();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getEmpId()).isEqualTo("12006");
        assertThat(result.get(0).isOccupied()).isTrue();
        assertThat(result.get(1).getEmpId()).isNull();
        assertThat(result.get(1).isOccupied()).isFalse();
    }

    @Test
    @DisplayName("getEmployees：完整映射員編、姓名、座位序號")
    void getEmployeesMapsFields() {
        Employee assigned = newEmp("12006", "王小明", 3);
        Employee unassigned = newEmp("10001", "吳建宏", null);
        when(seatDao.getEmployees()).thenReturn(List.of(assigned, unassigned));

        List<EmployeeDTO> result = service.getEmployees();

        assertThat(result).extracting(EmployeeDTO::getEmpId).containsExactly("12006", "10001");
        assertThat(result.get(0).getFloorSeatSeq()).isEqualTo(3);
        assertThat(result.get(1).getFloorSeatSeq()).isNull();
    }

    // ---- 儲存：業務規則 ----

    @Test
    @DisplayName("saveSeating：正常請求會組成 JSON 並呼叫 DAO 一次")
    void saveSeatingBuildsJsonAndCallsDao() throws Exception {
        SaveSeatingRequest req = requestOf(
                assignment("12006", 3),
                assignment("16142", 7));

        service.saveSeating(req);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(seatDao).saveSeating(json.capture());

        // 驗證 JSON 內容（順序、欄位皆正確）
        var parsed = mapper.readTree(json.getValue());
        assertThat(parsed.isArray()).isTrue();
        assertThat(parsed).hasSize(2);
        assertThat(parsed.get(0).get("empId").asText()).isEqualTo("12006");
        assertThat(parsed.get(0).get("floorSeatSeq").asInt()).isEqualTo(3);
        assertThat(parsed.get(1).get("empId").asText()).isEqualTo("16142");
    }

    @Test
    @DisplayName("saveSeating：空清單視為全部清空，仍會呼叫 DAO")
    void saveSeatingAllowsEmptyList() {
        service.saveSeating(requestOf());

        verify(seatDao).saveSeating("[]");
    }

    @Test
    @DisplayName("saveSeating：同一員工重複指派 → BusinessException，且不寫入 DB")
    void saveSeatingRejectsDuplicateEmployee() {
        SaveSeatingRequest req = requestOf(
                assignment("12006", 3),
                assignment("12006", 7));

        assertThatThrownBy(() -> service.saveSeating(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("12006");

        verify(seatDao, never()).saveSeating(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("saveSeating：同一座位重複指派 → BusinessException，且不寫入 DB")
    void saveSeatingRejectsDuplicateSeat() {
        SaveSeatingRequest req = requestOf(
                assignment("12006", 3),
                assignment("16142", 3));

        assertThatThrownBy(() -> service.saveSeating(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("3");

        verify(seatDao, never()).saveSeating(org.mockito.ArgumentMatchers.anyString());
    }

    // ---- 測試輔助 ----

    private static Seat newSeat(int seq, int floor, int no, String empId, String empName) {
        Seat s = new Seat();
        s.setFloorSeatSeq(seq);
        s.setFloorNo(floor);
        s.setSeatNo(no);
        s.setEmpId(empId);
        s.setEmpName(empName);
        return s;
    }

    private static Employee newEmp(String id, String name, Integer seq) {
        Employee e = new Employee();
        e.setEmpId(id);
        e.setName(name);
        e.setFloorSeatSeq(seq);
        return e;
    }

    private static SeatAssignmentDTO assignment(String empId, int seq) {
        SeatAssignmentDTO a = new SeatAssignmentDTO();
        a.setEmpId(empId);
        a.setFloorSeatSeq(seq);
        return a;
    }

    private static SaveSeatingRequest requestOf(SeatAssignmentDTO... assignments) {
        SaveSeatingRequest req = new SaveSeatingRequest();
        req.setAssignments(List.of(assignments));
        return req;
    }
}
