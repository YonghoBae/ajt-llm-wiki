package com.ajt.backend.global.error;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청값을 확인해주세요."),
    INVALID_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    ADMIN_PERMISSION_REQUIRED(HttpStatus.FORBIDDEN, "관리자 권한이 필요합니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),

    DEPARTMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "부서를 찾을 수 없습니다."),
    DEPARTMENT_NAME_DUPLICATED(HttpStatus.CONFLICT, "이미 사용 중인 부서 이름입니다."),
    DEPARTMENT_MANAGER_INVALID(HttpStatus.BAD_REQUEST, "부서 관리자로 지정할 수 없는 사용자입니다."),
    DEPARTMENT_MANAGER_DUPLICATED(HttpStatus.CONFLICT, "이미 다른 부서를 담당 중인 관리자입니다."),
    DEPARTMENT_IN_USE(HttpStatus.CONFLICT, "다른 데이터에서 사용 중인 부서는 삭제할 수 없습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
