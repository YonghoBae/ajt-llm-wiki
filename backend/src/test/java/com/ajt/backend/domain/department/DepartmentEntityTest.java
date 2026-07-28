package com.ajt.backend.domain.department;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ajt.backend.domain.member.AccountStatus;
import com.ajt.backend.domain.member.Member;
import com.ajt.backend.domain.member.Role;
import com.ajt.backend.domain.member.SignupStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@DisplayName("부서 엔티티 매핑과 도메인 규칙 테스트")
class DepartmentEntityTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("관리자 없이 부서를 생성하고 조회할 수 있다")
    void createDepartmentWithoutManager() {
        Department department = persistDepartment("개발팀");

        entityManager.flush();
        entityManager.clear();

        Department found = entityManager.find(Department.class, department.getId());

        assertNotNull(found);
        assertEquals("개발팀", found.getName());
        assertNull(found.getManager());
    }

    @Test
    @DisplayName("부서 관리자를 지정하고 해제할 수 있다")
    void assignAndClearManager() {
        Department department = persistDepartment("개발팀");
        Member manager = persistMember(department, "김관리");

        department.assignManager(manager);
        entityManager.flush();
        entityManager.clear();

        Department assigned = entityManager.find(Department.class, department.getId());
        assertEquals(manager.getId(), assigned.getManager().getId());

        assigned.clearManager();
        entityManager.flush();
        entityManager.clear();

        Department cleared = entityManager.find(Department.class, department.getId());
        assertNull(cleared.getManager());
    }

    @Test
    @DisplayName("부서명은 DB에서 중복될 수 없다")
    void departmentNameMustBeUnique() {
        persistDepartment("개발팀");

        assertThrows(RuntimeException.class, () -> {
            entityManager.persist(Department.create("개발팀", null));
            entityManager.flush();
        });
    }

    @Test
    @DisplayName("부서명은 null, 빈 문자열, 공백만 있는 문자열일 수 없다")
    void departmentNameMustNotBeBlank() {
        assertThrows(IllegalArgumentException.class, () -> Department.create(null, null));
        assertThrows(IllegalArgumentException.class, () -> Department.create("", null));
        assertThrows(IllegalArgumentException.class, () -> Department.create("   ", null));
    }

    @Test
    @DisplayName("부서명 앞뒤 공백은 제거된다")
    void departmentNameIsTrimmed() {
        Department department = Department.create(" 개발팀 ", null);

        assertEquals("개발팀", department.getName());
    }

    @Test
    @DisplayName("부서명 변경 시 공백만 있는 이름은 사용할 수 없다")
    void renameRequiresNonBlankName() {
        Department department = persistDepartment("개발팀");

        assertThrows(IllegalArgumentException.class, () -> department.rename("   "));
    }

    @Test
    @DisplayName("부서 관리자 지정 시 manager는 null일 수 없다")
    void assignManagerRequiresManager() {
        Department department = persistDepartment("개발팀");

        assertThrows(IllegalArgumentException.class, () -> department.assignManager(null));
    }

    @Test
    @DisplayName("한 관리자는 하나의 부서만 담당할 수 있다")
    void managerCanManageOnlyOneDepartment() {
        Department firstDepartment = persistDepartment("개발팀");
        Member manager = persistMember(firstDepartment, "김관리");
        firstDepartment.assignManager(manager);
        Department secondDepartment = persistDepartment("기획팀");

        assertThrows(RuntimeException.class, () -> {
            secondDepartment.assignManager(manager);
            entityManager.flush();
        });
    }

    private Department persistDepartment(String name) {
        Department department = Department.create(name, null);
        entityManager.persist(department);
        return department;
    }

    private Member persistMember(Department department, String name) {
        Member member = new Member(
                department,
                name,
                Role.ADMIN,
                SignupStatus.APPROVED,
                AccountStatus.ACTIVE
        );
        entityManager.persist(member);
        return member;
    }
}
