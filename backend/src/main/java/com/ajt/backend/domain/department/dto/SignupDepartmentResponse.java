package com.ajt.backend.domain.department.dto;

import com.ajt.backend.domain.department.Department;
import java.util.Objects;

/**
 * 회원가입용 부서 목록 응답. 관리자·직원 정보는 노출하지 않는다. (FR-USR-010)
 */
public record SignupDepartmentResponse(String departmentId, String name) {

    public static SignupDepartmentResponse from(Department department) {
        Objects.requireNonNull(department, "부서 정보는 필수입니다.");
        return new SignupDepartmentResponse(String.valueOf(department.getId()), department.getName());
    }
}
