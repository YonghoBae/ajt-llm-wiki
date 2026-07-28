package com.ajt.backend.domain.department;

import com.ajt.backend.domain.department.dto.DepartmentCreateRequest;
import com.ajt.backend.domain.department.dto.DepartmentListResponse;
import com.ajt.backend.domain.department.dto.DepartmentResponse;
import com.ajt.backend.domain.department.dto.DepartmentUpdateRequest;
import com.ajt.backend.domain.department.dto.SignupDepartmentListResponse;
import com.ajt.backend.domain.member.AccountStatus;
import com.ajt.backend.domain.member.Member;
import com.ajt.backend.domain.member.MemberRepository;
import com.ajt.backend.domain.member.Role;
import com.ajt.backend.domain.member.SignupStatus;
import com.ajt.backend.global.error.BusinessException;
import com.ajt.backend.global.error.ErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 부서 기능의 업무 규칙을 판단하는 계층이다.
 * 컨트롤러는 요청과 응답만 맡고, 중복 검사·관리자 자격·삭제 가능 여부는 여기서 결정한다.
 */
@Service
@Transactional(readOnly = true)
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final MemberRepository memberRepository;

    public DepartmentService(DepartmentRepository departmentRepository, MemberRepository memberRepository) {
        this.departmentRepository = departmentRepository;
        this.memberRepository = memberRepository;
    }

    /**
     * FR-USR-010, GET /api/v1/signup-departments.
     * 비로그인 회원가입 화면에는 부서 ID와 이름만 노출한다.
     */
    public SignupDepartmentListResponse getSignupDepartments() {
        return SignupDepartmentListResponse.from(departmentRepository.findAllByOrderByNameAsc());
    }

    /**
     * FR-USR-008, GET /api/v1/departments.
     * 관리자 화면에서는 부서 관리자 요약 정보를 함께 제공한다.
     */
    public DepartmentListResponse getDepartments() {
        return DepartmentListResponse.from(departmentRepository.findAllByOrderByNameAsc());
    }

    /**
     * FR-USR-008, POST /api/v1/departments.
     * 부서명 중복은 서비스에서 먼저 확인하고 DB unique 제약으로 한 번 더 방어한다.
     */
    @Transactional
    public DepartmentResponse createDepartment(DepartmentCreateRequest request) {
        String name = normalizeName(request.name());
        validateDuplicatedName(name);

        Member manager = findAssignableManager(request.managerId(), null);
        Department department = Department.create(name, manager);

        try {
            return DepartmentResponse.from(departmentRepository.saveAndFlush(department));
        } catch (DataIntegrityViolationException exception) {
            throw toDepartmentIntegrityException(exception, ErrorCode.DEPARTMENT_NAME_DUPLICATED);
        }
    }

    /**
     * FR-USR-008, PATCH /api/v1/departments/{departmentId}.
     * managerId가 null이면 부서 관리자 지정을 해제한다.
     */
    @Transactional
    public DepartmentResponse updateDepartment(String departmentId, DepartmentUpdateRequest request) {
        Long id = parseId(departmentId, "부서 ID가 올바르지 않습니다.");
        Department department = findDepartment(id);

        String name = normalizeName(request.name());
        validateDuplicatedNameForUpdate(name, id);
        department.rename(name);

        if (request.managerId() == null) {
            department.clearManager();
        } else {
            department.assignManager(findAssignableManager(request.managerId(), id));
        }

        try {
            departmentRepository.flush();
            return DepartmentResponse.from(department);
        } catch (DataIntegrityViolationException exception) {
            throw toDepartmentIntegrityException(exception, ErrorCode.DEPARTMENT_MANAGER_DUPLICATED);
        }
    }

    /**
     * FR-USR-008, DELETE /api/v1/departments/{departmentId}.
     * 직원이 소속된 부서는 삭제하지 않는다. 다른 업무 데이터 참조 검증은 각 도메인 연결 시 확장한다.
     */
    @Transactional
    public void deleteDepartment(String departmentId) {
        Long id = parseId(departmentId, "부서 ID가 올바르지 않습니다.");
        Department department = findDepartment(id);

        if (memberRepository.countByDepartmentId(id) > 0) {
            throw new BusinessException(ErrorCode.DEPARTMENT_IN_USE);
        }

        try {
            departmentRepository.delete(department);
            departmentRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessException(ErrorCode.DEPARTMENT_IN_USE);
        }
    }

    private Department findDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));
    }

    private Member findAssignableManager(String managerId, Long currentDepartmentId) {
        if (managerId == null) {
            return null;
        }

        Long id = parseId(managerId, "관리자 ID가 올바르지 않습니다.");
        Member manager = memberRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_MANAGER_INVALID));

        // FR-USR-008: 승인·활성 상태의 ADMIN만 부서 관리자로 지정할 수 있다.
        if (manager.getRole() != Role.ADMIN
                || manager.getSignupStatus() != SignupStatus.APPROVED
                || manager.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.DEPARTMENT_MANAGER_INVALID);
        }

        // 한 관리자는 동시에 한 부서만 담당할 수 있다.
        boolean alreadyAssigned = currentDepartmentId == null
                ? departmentRepository.existsByManagerId(id)
                : departmentRepository.existsByManagerIdAndIdNot(id, currentDepartmentId);
        if (alreadyAssigned) {
            throw new BusinessException(ErrorCode.DEPARTMENT_MANAGER_DUPLICATED);
        }

        return manager;
    }

    private void validateDuplicatedName(String name) {
        if (departmentRepository.existsByName(name)) {
            throw new BusinessException(ErrorCode.DEPARTMENT_NAME_DUPLICATED);
        }
    }

    private void validateDuplicatedNameForUpdate(String name, Long departmentId) {
        if (departmentRepository.existsByNameAndIdNot(name, departmentId)) {
            throw new BusinessException(ErrorCode.DEPARTMENT_NAME_DUPLICATED);
        }
    }

    private String normalizeName(String name) {
        return Department.normalizeName(name);
    }

    private Long parseId(String id, String message) {
        try {
            return Long.valueOf(id);
        } catch (NumberFormatException exception) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, message);
        }
    }

    private BusinessException toDepartmentIntegrityException(
            DataIntegrityViolationException exception,
            ErrorCode fallbackErrorCode
    ) {
        String message = exception.getMostSpecificCause().getMessage();
        if (message != null) {
            String lowerMessage = message.toLowerCase();
            if (lowerMessage.contains("manager")) {
                return new BusinessException(ErrorCode.DEPARTMENT_MANAGER_DUPLICATED);
            }
            if (lowerMessage.contains("name")) {
                return new BusinessException(ErrorCode.DEPARTMENT_NAME_DUPLICATED);
            }
        }

        return new BusinessException(fallbackErrorCode);
    }
}
