package com.ajt.backend.domain.department.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * POST /api/v1/departments 요청 상자다.
 * 관리자가 새 부서를 만들 때 부서명과 선택 관리자 ID를 보낸다.
 */
public record DepartmentCreateRequest(
        @NotBlank(message = "부서명은 필수 입력 항목입니다.")
        @Size(max = 50, message = "부서명은 50자 이하여야 합니다.")
        String name,

        String managerId
) {
}
