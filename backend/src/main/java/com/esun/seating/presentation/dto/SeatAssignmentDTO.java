package com.esun.seating.presentation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * 展示層 - 單筆座位指派。
 *
 * <p>欄位以 Bean Validation 嚴格驗證，是防止異常 / 注入 payload 的第一道關卡：
 * <ul>
 *   <li>empId 僅接受固定 5 位數字。</li>
 *   <li>floorSeatSeq 必須為正整數。</li>
 * </ul>
 */
public class SeatAssignmentDTO {

    @NotNull(message = "員編不可為空")
    @Pattern(regexp = "^\\d{5}$", message = "員編須為固定 5 碼數字")
    private String empId;

    @NotNull(message = "座位序號不可為空")
    @Positive(message = "座位序號須為正整數")
    private Integer floorSeatSeq;

    public String getEmpId() {
        return empId;
    }

    public void setEmpId(String empId) {
        this.empId = empId;
    }

    public Integer getFloorSeatSeq() {
        return floorSeatSeq;
    }

    public void setFloorSeatSeq(Integer floorSeatSeq) {
        this.floorSeatSeq = floorSeatSeq;
    }
}
