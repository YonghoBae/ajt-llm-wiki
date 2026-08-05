package com.ajt.backend.domain.wiki.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Wiki 공간 목차 형식")
class WikiIndexTest {

    @Test
    @DisplayName("항목을 다시 쓰면 사람이 읽을 수 있는 Markdown이 된다")
    void rendersReparsableIndex() {
        String rendered = WikiIndex.render(List.of(
                new WikiIndex.Entry(101L, "휴가 규정", "연차와 반차 사용 기준"),
                new WikiIndex.Entry(102L, "취업 규칙", null)
        ));

        assertThat(rendered).isEqualTo("""
                # 목차

                - [휴가 규정](pages/101.md) — 연차와 반차 사용 기준
                - [취업 규칙](pages/102.md)""");
    }

    @Test
    @DisplayName("제목 없는 목차 항목은 만들 수 없다")
    void rejectsBlankTitle() {
        assertThatThrownBy(() -> new WikiIndex.Entry(101L, " ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("제목");
    }
}
