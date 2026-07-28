package com.ajt.backend.domain.department;

import com.ajt.backend.domain.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * 부서 엔티티.
 *
 * 주의할 점 (Service 구현 시 반드시 반영):
 *
 * 1. 동시성: manager_id는 DB unique 제약(uk_department_manager)이 걸려있어
 *    "이 관리자가 이미 다른 부서를 담당 중인가"를 조회로 먼저 검증해도
 *    동시 요청에서는 레이스가 발생할 수 있다. Service에서
 *    DataIntegrityViolationException을 잡아 409(관리자 중복 지정)로
 *    변환하는 처리를 반드시 추가할 것. 조회 검증만 믿고 끝내지 말 것.
 *
 * 2. LAZY 로딩: manager는 FetchType.LAZY이고 open-in-view: false 설정이라
 *    Controller까지 엔티티를 들고 나가면 LazyInitializationException이
 *    발생한다. DTO 변환(ManagerResponse.from 등)은 반드시 @Transactional이
 *    걸린 Service 메서드 안에서 끝낼 것.
 *
 * 3. 생성자 스타일: 이 클래스는 private 생성자 + static create() 팩토리를
 *    쓰는데 Member는 public 생성자를 쓴다. 스타일이 갈려있으니 두 엔티티가
 *    더 늘기 전에 하나로 통일할 것.
 *
 * 4. equals/hashCode를 오버라이드하지 않았다. 지금은 문제없지만 Set에
 *    담거나 계층 간 비교가 필요해지면 그때 정의할 것.
 */
@Entity
@Table(name = "department")
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "department_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id", unique = true)
    private Member manager;

    protected Department() {
    }

    private Department(String name, Member manager) {
        this.name = validateName(name);
        this.manager = manager;
    }

    public static Department create(String name, Member manager) {
        return new Department(name, manager);
    }

    public void rename(String name) {
        this.name = validateName(name);
    }

    public void assignManager(Member manager) {
        if (manager == null) {
            throw new IllegalArgumentException("관리자는 필수 선택 항목입니다.");
        }
        this.manager = manager;
    }

    public void clearManager() {
        this.manager = null;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Member getManager() {
        return manager;
    }

    public static String normalizeName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("부서명은 필수 입력 항목입니다.");
        }

        String trimmedName = name.trim();
        if (trimmedName.isBlank()) {
            throw new IllegalArgumentException("부서명은 필수 입력 항목입니다.");
        }

        // API 입력값의 앞뒤 공백은 같은 부서명으로 취급해 중복과 표시 흔들림을 줄인다.
        return trimmedName;
    }

    private static String validateName(String name) {
        return normalizeName(name);
    }
}
