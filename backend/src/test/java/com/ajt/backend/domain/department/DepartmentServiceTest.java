package com.ajt.backend.domain.department;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ajt.backend.domain.department.dto.DepartmentCreateRequest;
import com.ajt.backend.domain.department.dto.DepartmentResponse;
import com.ajt.backend.domain.department.dto.DepartmentUpdateRequest;
import com.ajt.backend.domain.member.AccountStatus;
import com.ajt.backend.domain.member.Member;
import com.ajt.backend.domain.member.Role;
import com.ajt.backend.domain.member.SignupStatus;
import com.ajt.backend.global.error.BusinessException;
import com.ajt.backend.global.error.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@Import(DepartmentService.class)
class DepartmentServiceTest {

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private EntityManager entityManager;

    @Test
    void getSignupDepartmentsReturnsItemsOnly() {
        persistDepartment("인사부");
        persistDepartment("개발부");

        var response = departmentService.getSignupDepartments();

        assertEquals(2, response.items().size());
        assertEquals("개발부", response.items().get(0).name());
    }

    @Test
    void createDepartmentTrimsName() {
        DepartmentResponse response = departmentService.createDepartment(new DepartmentCreateRequest(" 개발부 ", null));

        assertEquals("개발부", response.name());
    }

    @Test
    void createDepartmentRejectsDuplicatedName() {
        departmentService.createDepartment(new DepartmentCreateRequest("개발부", null));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> departmentService.createDepartment(new DepartmentCreateRequest("개발부", null)));

        assertEquals(ErrorCode.DEPARTMENT_NAME_DUPLICATED, exception.errorCode());
    }

    @Test
    void updateDepartmentCanAssignAndClearManager() {
        Department memberDepartment = persistDepartment("인사부");
        Member manager = persistMember(memberDepartment, "김관리", Role.ADMIN, SignupStatus.APPROVED, AccountStatus.ACTIVE);
        Department targetDepartment = persistDepartment("개발부");

        DepartmentResponse assigned = departmentService.updateDepartment(
                String.valueOf(targetDepartment.getId()),
                new DepartmentUpdateRequest("개발부", String.valueOf(manager.getId()))
        );
        assertEquals(String.valueOf(manager.getId()), assigned.manager().userId());

        DepartmentResponse cleared = departmentService.updateDepartment(
                String.valueOf(targetDepartment.getId()),
                new DepartmentUpdateRequest("개발부", null)
        );
        assertEquals(null, cleared.manager());
    }

    @Test
    void updateDepartmentRejectsInvalidManager() {
        Department memberDepartment = persistDepartment("인사부");
        Member employee = persistMember(memberDepartment, "김사원", Role.EMPLOYEE, SignupStatus.APPROVED, AccountStatus.ACTIVE);
        Department targetDepartment = persistDepartment("개발부");

        BusinessException exception = assertThrows(BusinessException.class,
                () -> departmentService.updateDepartment(
                        String.valueOf(targetDepartment.getId()),
                        new DepartmentUpdateRequest("개발부", String.valueOf(employee.getId()))
                ));

        assertEquals(ErrorCode.DEPARTMENT_MANAGER_INVALID, exception.errorCode());
    }

    @Test
    void deleteDepartmentRejectsDepartmentWithMember() {
        Department department = persistDepartment("개발부");
        persistMember(department, "김사원", Role.EMPLOYEE, SignupStatus.APPROVED, AccountStatus.ACTIVE);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> departmentService.deleteDepartment(String.valueOf(department.getId())));

        assertEquals(ErrorCode.DEPARTMENT_IN_USE, exception.errorCode());
    }

    private Department persistDepartment(String name) {
        Department department = Department.create(name, null);
        entityManager.persist(department);
        entityManager.flush();
        return department;
    }

    private Member persistMember(
            Department department,
            String name,
            Role role,
            SignupStatus signupStatus,
            AccountStatus accountStatus
    ) {
        Member member = new Member(department, name, role, signupStatus, accountStatus);
        entityManager.persist(member);
        entityManager.flush();
        return member;
    }
}
