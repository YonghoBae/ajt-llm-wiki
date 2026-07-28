package com.ajt.backend.domain.department;

import com.ajt.backend.domain.department.dto.DepartmentCreateRequest;
import com.ajt.backend.domain.department.dto.DepartmentListResponse;
import com.ajt.backend.domain.department.dto.DepartmentResponse;
import com.ajt.backend.domain.department.dto.DepartmentUpdateRequest;
import com.ajt.backend.domain.department.dto.SignupDepartmentListResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 부서 API의 HTTP 입구다.
 * 요청 검증은 DTO와 Validation이 맡고, 부서 업무 규칙은 DepartmentService에 위임한다.
 */
@RestController
@RequestMapping("/api/v1")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    /**
     * FR-USR-010, GET /api/v1/signup-departments.
     * 회원가입 화면용 공개 API라서 SecurityConfig에서도 인증 없이 허용한다.
     */
    @GetMapping("/signup-departments")
    public SignupDepartmentListResponse getSignupDepartments() {
        return departmentService.getSignupDepartments();
    }

    /**
     * FR-USR-008, GET /api/v1/departments.
     * 로그인 후 사용자 관리와 문서·일정 공개 범위 선택에서 사용하는 부서 목록이다.
     */
    @GetMapping("/departments")
    public DepartmentListResponse getDepartments() {
        return departmentService.getDepartments();
    }

    /**
     * FR-USR-008, POST /api/v1/departments.
     * 관리자 권한 검증은 JWT/RBAC 구현 시 Security 계층에서 연결한다.
     */
    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse createDepartment(@Valid @RequestBody DepartmentCreateRequest request) {
        return departmentService.createDepartment(request);
    }

    /**
     * FR-USR-008, PATCH /api/v1/departments/{departmentId}.
     * managerId가 null이면 부서 관리자를 해제한다는 Postman 계약을 따른다.
     */
    @PatchMapping("/departments/{departmentId}")
    public DepartmentResponse updateDepartment(
            @PathVariable String departmentId,
            @Valid @RequestBody DepartmentUpdateRequest request
    ) {
        return departmentService.updateDepartment(departmentId, request);
    }

    /**
     * FR-USR-008, DELETE /api/v1/departments/{departmentId}.
     * 삭제 가능 여부는 서비스가 직원 소속 여부와 DB 참조 제약으로 판단한다.
     */
    @DeleteMapping("/departments/{departmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDepartment(@PathVariable String departmentId) {
        departmentService.deleteDepartment(departmentId);
    }
}
