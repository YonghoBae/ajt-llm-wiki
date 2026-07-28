package com.ajt.backend.domain.department;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajt.backend.domain.department.dto.DepartmentCreateRequest;
import com.ajt.backend.domain.department.dto.DepartmentListResponse;
import com.ajt.backend.domain.department.dto.DepartmentManagerResponse;
import com.ajt.backend.domain.department.dto.DepartmentResponse;
import com.ajt.backend.domain.department.dto.DepartmentUpdateRequest;
import com.ajt.backend.domain.department.dto.SignupDepartmentListResponse;
import com.ajt.backend.domain.department.dto.SignupDepartmentResponse;
import com.ajt.backend.global.config.SecurityConfig;
import com.ajt.backend.global.error.RestAccessDeniedHandler;
import com.ajt.backend.global.error.RestAuthenticationEntryPoint;
import com.ajt.backend.global.error.SecurityErrorResponseWriter;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DepartmentController.class)
@Import({
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        SecurityErrorResponseWriter.class
})
@DisplayName("부서 컨트롤러 API 응답 테스트")
class DepartmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DepartmentService departmentService;

    @Test
    @DisplayName("회원가입용 부서 목록은 인증 없이 items 배열로 응답한다")
    void getSignupDepartmentsReturnsItems() throws Exception {
        when(departmentService.getSignupDepartments()).thenReturn(new SignupDepartmentListResponse(List.of(
                new SignupDepartmentResponse("1", "개발부")
        )));

        mockMvc.perform(get("/api/v1/signup-departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].departmentId").value("1"))
                .andExpect(jsonPath("$.items[0].name").value("개발부"));
    }

    @Test
    @WithMockUser
    @DisplayName("관리자 부서 목록은 부서와 지정 관리자 요약 정보를 응답한다")
    void getDepartmentsReturnsManagerSummary() throws Exception {
        when(departmentService.getDepartments()).thenReturn(new DepartmentListResponse(List.of(
                new DepartmentResponse("1", "개발부", new DepartmentManagerResponse("7", "김관리"))
        )));

        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].departmentId").value("1"))
                .andExpect(jsonPath("$.items[0].manager.userId").value("7"))
                .andExpect(jsonPath("$.items[0].manager.name").value("김관리"));
    }

    @Test
    @WithMockUser
    @DisplayName("부서 생성 요청은 201 Created와 생성된 부서를 응답한다")
    void createDepartmentReturnsCreatedDepartment() throws Exception {
        when(departmentService.createDepartment(any(DepartmentCreateRequest.class)))
                .thenReturn(new DepartmentResponse("1", "개발부", null));

        mockMvc.perform(post("/api/v1/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(csrf())
                        .content("{\"name\":\"개발부\",\"managerId\":null}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").value("1"))
                .andExpect(jsonPath("$.name").value("개발부"))
                .andExpect(jsonPath("$.manager").doesNotExist());
    }

    @Test
    @WithMockUser
    @DisplayName("부서 수정 요청은 수정된 부서와 관리자 정보를 응답한다")
    void updateDepartmentReturnsUpdatedDepartment() throws Exception {
        when(departmentService.updateDepartment(eq("1"), any(DepartmentUpdateRequest.class)))
                .thenReturn(new DepartmentResponse("1", "개발부", new DepartmentManagerResponse("7", "김관리")));

        mockMvc.perform(patch("/api/v1/departments/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(csrf())
                        .content("{\"name\":\"개발부\",\"managerId\":\"7\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentId").value("1"))
                .andExpect(jsonPath("$.manager.userId").value("7"));
    }

    @Test
    @WithMockUser
    @DisplayName("부서 삭제 요청은 204 No Content를 응답한다")
    void deleteDepartmentReturnsNoContent() throws Exception {
        doNothing().when(departmentService).deleteDepartment("1");

        mockMvc.perform(delete("/api/v1/departments/1").with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser
    @DisplayName("부서 생성 요청에서 부서명이 비어 있으면 한글 Validation 오류를 응답한다")
    void createDepartmentValidatesName() throws Exception {
        mockMvc.perform(post("/api/v1/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(csrf())
                        .content("{\"name\":\"\",\"managerId\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].reason").value("부서명은 필수 입력 항목입니다."));
    }
}
