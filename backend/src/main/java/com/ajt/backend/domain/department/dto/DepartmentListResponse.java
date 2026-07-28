package com.ajt.backend.domain.department.dto;

import com.ajt.backend.domain.department.Department;
import java.util.List;
import java.util.Objects;

/**
 * GET /api/v1/departments 목록 응답 상자다.
 * Postman 계약에 맞춰 부서 배열을 items 필드에 담는다.
 */
public record DepartmentListResponse(List<DepartmentResponse> items) {

    public static DepartmentListResponse from(List<Department> departments) {
        Objects.requireNonNull(departments, "부서 목록은 필수입니다.");

        return new DepartmentListResponse(
                departments.stream()
                        .map(DepartmentResponse::from)
                        .toList()
        );
    }
}
