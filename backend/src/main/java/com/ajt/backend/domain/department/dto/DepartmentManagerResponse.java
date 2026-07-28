package com.ajt.backend.domain.department.dto;

import com.ajt.backend.domain.member.Member;

/**
 * 부서 목록에 함께 표시할 관리자 요약 정보다.
 * Postman 계약상 관리자 전체 정보가 아니라 ID와 이름만 내려준다.
 */
public record DepartmentManagerResponse(String userId, String name) {

    public static DepartmentManagerResponse from(Member manager) {
        if (manager == null) {
            return null;
        }
        return new DepartmentManagerResponse(String.valueOf(manager.getId()), manager.getName());
    }
}
