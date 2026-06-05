package com.esun.seating.presentation;

import com.esun.seating.business.SeatService;
import com.esun.seating.common.BusinessException;
import com.esun.seating.common.GlobalExceptionHandler;
import com.esun.seating.presentation.dto.EmployeeDTO;
import com.esun.seating.presentation.dto.SeatDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 展示層 - {@link SeatController} Web 層測試。
 *
 * <p>使用 {@code @WebMvcTest} 僅載入 MVC 與 {@link GlobalExceptionHandler}，
 * 以 MockMvc 驗證路由、輸入驗證與例外 → HTTP 狀態碼對應。Service 以 MockBean 模擬。
 */
@WebMvcTest(SeatController.class)
@Import(GlobalExceptionHandler.class)
class SeatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SeatService seatService;

    // ---- 查詢 ----

    @Test
    @DisplayName("GET /api/seats：回傳座位清單，外層為統一格式")
    void getSeats() throws Exception {
        SeatDTO dto = new SeatDTO();
        dto.setFloorSeatSeq(3);
        dto.setFloorNo(1);
        dto.setSeatNo(3);
        dto.setEmpId("12006");
        dto.setEmpName("王小明");
        dto.setOccupied(true);
        when(seatService.getSeatingChart()).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].empId").value("12006"))
                .andExpect(jsonPath("$.data[0].occupied").value(true));
    }

    @Test
    @DisplayName("GET /api/employees：回傳員工清單")
    void getEmployees() throws Exception {
        EmployeeDTO e = new EmployeeDTO();
        e.setEmpId("10001");
        e.setName("吳建宏");
        when(seatService.getEmployees()).thenReturn(List.of(e));

        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].empId").value("10001"))
                .andExpect(jsonPath("$.data[0].name").value("吳建宏"));
    }

    // ---- 儲存：成功 ----

    @Test
    @DisplayName("POST /api/seats/save：合法請求回傳成功")
    void saveValid() throws Exception {
        doNothing().when(seatService).saveSeating(any());

        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[{\"empId\":\"12006\",\"floorSeatSeq\":3}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("座位安排已成功儲存"));
    }

    @Test
    @DisplayName("POST /api/seats/save：空清單合法（全部清空）")
    void saveEmptyList() throws Exception {
        doNothing().when(seatService).saveSeating(any());

        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ---- 儲存：輸入驗證 400 ----

    @Test
    @DisplayName("POST：員編非 5 碼 → 400")
    void saveRejectsNon5DigitEmpId() throws Exception {
        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[{\"empId\":\"123\",\"floorSeatSeq\":3}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST：員編含非數字 → 400")
    void saveRejectsNonNumericEmpId() throws Exception {
        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[{\"empId\":\"1200X\",\"floorSeatSeq\":3}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST：座位序號非正整數 → 400")
    void saveRejectsNonPositiveSeq() throws Exception {
        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[{\"empId\":\"12006\",\"floorSeatSeq\":0}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST：JSON 格式錯誤 → 400")
    void saveRejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not-json "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    // ---- 儲存：例外 → 狀態碼 ----

    @Test
    @DisplayName("POST：業務例外 → 400 並回傳訊息")
    void saveBusinessExceptionMapsTo400() throws Exception {
        doThrow(new BusinessException("座位序號 3 被重複指派"))
                .when(seatService).saveSeating(any());

        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[{\"empId\":\"12006\",\"floorSeatSeq\":3}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("座位序號 3 被重複指派"));
    }

    @Test
    @DisplayName("POST：資料完整性衝突 → 409")
    void saveIntegrityExceptionMapsTo409() throws Exception {
        doThrow(new DataIntegrityViolationException("duplicate key"))
                .when(seatService).saveSeating(any());

        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[{\"empId\":\"12006\",\"floorSeatSeq\":3}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST：未預期錯誤 → 500（且不洩漏底層訊息）")
    void saveUnexpectedExceptionMapsTo500() throws Exception {
        doThrow(new RuntimeException("DB connection lost"))
                .when(seatService).saveSeating(any());

        mockMvc.perform(post("/api/seats/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignments\":[{\"empId\":\"12006\",\"floorSeatSeq\":3}]}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("系統發生未預期錯誤，請稍後再試。"));
    }
}
