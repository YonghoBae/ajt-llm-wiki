package com.ajt.backend.domain.department.dto;

import com.ajt.backend.domain.department.Department;
import java.util.List;
import java.util.Objects;

/**
 * GET /api/v1/signup-departments 목록 응답 상자다.
 * 회원가입 화면에는 관리자나 직원 정보 없이 가입 가능한 부서만 보여준다.
 */
public record SignupDepartmentListResponse(List<SignupDepartmentResponse> items) {

    public static SignupDepartmentListResponse from(List<Department> departments) {
        Objects.requireNonNull(departments, "부서 목록은 필수입니다.");

        // Postman API 계약은 부서 배열을 바로 반환하지 않고 items 필드로 감싼다.
        return new SignupDepartmentListResponse(
                departments.stream()
                        .map(SignupDepartmentResponse::from)
                        .toList()
        );
    }
}
