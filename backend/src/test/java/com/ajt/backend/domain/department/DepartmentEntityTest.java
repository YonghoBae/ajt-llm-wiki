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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
class DepartmentEntityTest {

    @Autowired
    private EntityManager entityManager;

    @Test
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
    void departmentNameMustBeUnique() {
        persistDepartment("개발팀");

        assertThrows(RuntimeException.class, () -> {
            entityManager.persist(Department.create("개발팀", null));
            entityManager.flush();
        });
    }

    @Test
    void departmentNameMustNotBeBlank() {
        assertThrows(IllegalArgumentException.class, () -> Department.create(null, null));
        assertThrows(IllegalArgumentException.class, () -> Department.create("", null));
        assertThrows(IllegalArgumentException.class, () -> Department.create("   ", null));
    }

    @Test
    void departmentNameIsTrimmed() {
        Department department = Department.create(" 개발팀 ", null);

        assertEquals("개발팀", department.getName());
    }

    @Test
    void renameRequiresNonBlankName() {
        Department department = persistDepartment("개발팀");

        assertThrows(IllegalArgumentException.class, () -> department.rename("   "));
    }

    @Test
    void assignManagerRequiresManager() {
        Department department = persistDepartment("개발팀");

        assertThrows(IllegalArgumentException.class, () -> department.assignManager(null));
    }

    @Test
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
