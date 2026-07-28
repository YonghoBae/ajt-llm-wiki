package com.ajt.backend.domain.member;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 회원 데이터를 DB에서 찾는 창구다.
 * 부서 서비스에서는 관리자 지정 검증과 부서 삭제 가능 여부 확인에 사용한다.
 */
public interface MemberRepository extends JpaRepository<Member, Long> {

    // 직원이 한 명이라도 소속된 부서는 FR-USR-008 정책상 삭제할 수 없다.
    long countByDepartmentId(Long departmentId);
}
