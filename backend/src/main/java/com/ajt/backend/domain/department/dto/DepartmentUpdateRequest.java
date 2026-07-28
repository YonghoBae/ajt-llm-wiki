package com.ajt.backend.domain.department.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * PATCH /api/v1/departments/{departmentId} 요청 상자다.
 * managerId가 null이면 부서 관리자를 해제한다는 API 계약을 따른다.
 */
public record DepartmentUpdateRequest(
        @NotBlank(message = "부서명은 필수 입력 항목입니다.")
        @Size(max = 50, message = "부서명은 50자 이하여야 합니다.")
        String name,

        String managerId
) {
}
