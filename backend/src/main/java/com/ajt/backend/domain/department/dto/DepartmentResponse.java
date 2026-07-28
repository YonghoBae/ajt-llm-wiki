package com.ajt.backend.domain.department.dto;

import com.ajt.backend.domain.department.Department;
import java.util.Objects;

/**
 * 관리자 부서 API의 부서 한 건 응답 상자다.
 * GET/POST/PATCH /api/v1/departments 응답 형식을 맞춘다.
 */
public record DepartmentResponse(
        String departmentId,
        String name,
        DepartmentManagerResponse manager
) {

    public static DepartmentResponse from(Department department) {
        Objects.requireNonNull(department, "부서 정보는 필수입니다.");
        return new DepartmentResponse(
                String.valueOf(department.getId()),
                department.getName(),
                DepartmentManagerResponse.from(department.getManager())
        );
    }
}
