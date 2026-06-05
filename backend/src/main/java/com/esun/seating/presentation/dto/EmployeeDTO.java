package com.esun.seating.presentation.dto;

/**
 * 展示層 - 員工回應 DTO（供前端下拉選單）。
 */
public class EmployeeDTO {

    private String empId;
    private String name;
    private Integer floorSeatSeq;

    public String getEmpId() {
        return empId;
    }

    public void setEmpId(String empId) {
        this.empId = empId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getFloorSeatSeq() {
        return floorSeatSeq;
    }

    public void setFloorSeatSeq(Integer floorSeatSeq) {
        this.floorSeatSeq = floorSeatSeq;
    }
}
