package com.esun.seating.business;

import com.esun.seating.common.BusinessException;
import com.esun.seating.common.model.Employee;
import com.esun.seating.common.model.Seat;
import com.esun.seating.data.SeatDao;
import com.esun.seating.presentation.dto.EmployeeDTO;
import com.esun.seating.presentation.dto.SaveSeatingRequest;
import com.esun.seating.presentation.dto.SeatAssignmentDTO;
import com.esun.seating.presentation.dto.SeatDTO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 業務層 - 座位安排服務實作。
 *
 * <p>負責：
 * <ol>
 *   <li>業務規則檢核（員工 / 座位不可重複指派）。</li>
 *   <li>領域模型與 DTO 之間的轉換。</li>
 *   <li>將請求組為 JSON 交由 Stored Procedure 在單一交易內寫入。</li>
 * </ol>
 *
 * <p>交易（Transaction）由 {@code sp_save_seating} 內部以
 * START TRANSACTION / COMMIT / ROLLBACK 自行管理，因此此處不另外
 * 標註 {@code @Transactional}，避免與 SP 內部交易交互影響。
 */
@Service
public class SeatServiceImpl implements SeatService {

    private final SeatDao seatDao;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SeatServiceImpl(SeatDao seatDao) {
        this.seatDao = seatDao;
    }

    @Override
    public List<SeatDTO> getSeatingChart() {
        return seatDao.getSeatingChart().stream()
                .map(this::toSeatDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<EmployeeDTO> getEmployees() {
        return seatDao.getEmployees().stream()
                .map(this::toEmployeeDTO)
                .collect(Collectors.toList());
    }

    @Override
    public void saveSeating(SaveSeatingRequest request) {
        List<SeatAssignmentDTO> assignments = request.getAssignments();

        // 業務檢核：同一員工 / 同一座位不可出現兩次
        Set<String> empIds = new HashSet<>();
        Set<Integer> seatSeqs = new HashSet<>();
        for (SeatAssignmentDTO a : assignments) {
            if (!empIds.add(a.getEmpId())) {
                throw new BusinessException("員工 " + a.getEmpId() + " 重複指派座位");
            }
            if (!seatSeqs.add(a.getFloorSeatSeq())) {
                throw new BusinessException("座位序號 " + a.getFloorSeatSeq() + " 被重複指派");
            }
        }

        // 組成 JSON 字串交給 Stored Procedure 處理
        String json;
        try {
            json = objectMapper.writeValueAsString(assignments);
        } catch (JsonProcessingException e) {
            throw new BusinessException("座位資料格式錯誤");
        }
        seatDao.saveSeating(json);
    }

    // ---- 轉換 helper ----

    private SeatDTO toSeatDTO(Seat seat) {
        SeatDTO dto = new SeatDTO();
        dto.setFloorSeatSeq(seat.getFloorSeatSeq());
        dto.setFloorNo(seat.getFloorNo());
        dto.setSeatNo(seat.getSeatNo());
        dto.setEmpId(seat.getEmpId());
        dto.setEmpName(seat.getEmpName());
        dto.setOccupied(seat.getEmpId() != null);
        return dto;
    }

    private EmployeeDTO toEmployeeDTO(Employee emp) {
        EmployeeDTO dto = new EmployeeDTO();
        dto.setEmpId(emp.getEmpId());
        dto.setName(emp.getName());
        dto.setFloorSeatSeq(emp.getFloorSeatSeq());
        return dto;
    }
}
