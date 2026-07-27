package com.ajt.backend.domain.member;

import com.ajt.backend.domain.department.Department;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 부서(department) 기능의 매니저 지정·검증을 위한 최소 스텁 엔티티다.
 * email, passwordHash, employeeNo, createdAt/updatedAt 등 나머지 컬럼은
 * S15P11B106-40(DB 스키마)·S15P11B106-47~49(인증) 작업에서 채운다.
 */
@Entity
@Table(name = "member")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Column(nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "signup_status", nullable = false, length = 30)
    private SignupStatus signupStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 30)
    private AccountStatus accountStatus;

    protected Member() {
    }

    public Member(Department department, String name, Role role, SignupStatus signupStatus, AccountStatus accountStatus) {
        this.department = department;
        this.name = name;
        this.role = role;
        this.signupStatus = signupStatus;
        this.accountStatus = accountStatus;
    }

    public Long getId() {
        return id;
    }

    public Department getDepartment() {
        return department;
    }

    public String getName() {
        return name;
    }

    public Role getRole() {
        return role;
    }

    public SignupStatus getSignupStatus() {
        return signupStatus;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }
}
