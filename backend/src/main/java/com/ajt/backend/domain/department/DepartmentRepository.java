package com.ajt.backend.domain.department;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 부서 데이터를 DB에서 찾고 저장하는 창구다.
 * S15P11B106-51 부서 API에서 목록 조회, 중복 검사, 관리자 중복 지정 검사를 담당한다.
 */
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    // 회원가입 화면과 관리자 화면에서 항상 같은 순서로 보이도록 이름순으로 조회한다.
    List<Department> findAllByOrderByNameAsc();

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);

    boolean existsByManagerId(Long managerId);

    boolean existsByManagerIdAndIdNot(Long managerId, Long id);
}
