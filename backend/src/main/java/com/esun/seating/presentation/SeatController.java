package com.esun.seating.presentation;

import com.esun.seating.business.SeatService;
import com.esun.seating.common.ApiResponse;
import com.esun.seating.presentation.dto.EmployeeDTO;
import com.esun.seating.presentation.dto.SaveSeatingRequest;
import com.esun.seating.presentation.dto.SeatDTO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 展示層 - 座位系統 RESTful API。
 *
 * <ul>
 *   <li>GET  /api/seats        取得各樓層座位</li>
 *   <li>GET  /api/employees    取得員工清單（下拉選單）</li>
 *   <li>POST /api/seats/save   儲存座位安排</li>
 * </ul>
 */
@RestController
@RequestMapping("/api")
public class SeatController {

    private final SeatService seatService;

    public SeatController(SeatService seatService) {
        this.seatService = seatService;
    }

    @GetMapping("/seats")
    public ApiResponse<List<SeatDTO>> getSeats() {
        return ApiResponse.ok(seatService.getSeatingChart());
    }

    @GetMapping("/employees")
    public ApiResponse<List<EmployeeDTO>> getEmployees() {
        return ApiResponse.ok(seatService.getEmployees());
    }

    @PostMapping("/seats/save")
    public ApiResponse<Void> saveSeats(@Valid @RequestBody SaveSeatingRequest request) {
        seatService.saveSeating(request);
        return ApiResponse.ok("座位安排已成功儲存", null);
    }
}
