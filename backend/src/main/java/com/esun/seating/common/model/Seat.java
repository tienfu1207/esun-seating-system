package com.esun.seating.common.model;

/**
 * 共用層 - 座位領域模型（對應 sp_get_seating_chart 的結果列）。
 */
public class Seat {

    private Integer floorSeatSeq;
    private Integer floorNo;
    private Integer seatNo;
    /** 佔用此座位的員編；null 表示空位。 */
    private String empId;
    private String empName;

    public Integer getFloorSeatSeq() {
        return floorSeatSeq;
    }

    public void setFloorSeatSeq(Integer floorSeatSeq) {
        this.floorSeatSeq = floorSeatSeq;
    }

    public Integer getFloorNo() {
        return floorNo;
    }

    public void setFloorNo(Integer floorNo) {
        this.floorNo = floorNo;
    }

    public Integer getSeatNo() {
        return seatNo;
    }

    public void setSeatNo(Integer seatNo) {
        this.seatNo = seatNo;
    }

    public String getEmpId() {
        return empId;
    }

    public void setEmpId(String empId) {
        this.empId = empId;
    }

    public String getEmpName() {
        return empName;
    }

    public void setEmpName(String empName) {
        this.empName = empName;
    }
}
