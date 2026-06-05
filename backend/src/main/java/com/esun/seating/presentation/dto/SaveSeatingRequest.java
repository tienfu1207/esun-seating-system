package com.esun.seating.presentation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

/**
 * 展示層 - 儲存座位請求。
 *
 * <p>{@code assignments} 代表「送出後期望的完整座位狀態」，
 * 未出現在清單中的員工視為未佔用任何座位（即被清空）。
 */
public class SaveSeatingRequest {

    @NotNull(message = "座位清單不可為空")
    @Size(max = 1000, message = "座位指派筆數超過上限")
    @Valid
    private List<SeatAssignmentDTO> assignments = new ArrayList<>();

    public List<SeatAssignmentDTO> getAssignments() {
        return assignments;
    }

    public void setAssignments(List<SeatAssignmentDTO> assignments) {
        this.assignments = assignments;
    }
}
