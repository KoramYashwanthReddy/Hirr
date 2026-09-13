package com.hyrrapp.common.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseTest {

    @Test
    @DisplayName("Should build PageResponse from Spring Data Page")
    void testOfPage() {
        List<String> items = List.of("item1", "item2", "item3");
        Page<String> page = new PageImpl<>(items, PageRequest.of(0, 10), 3);

        PageResponse<String> response = PageResponse.of(page);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).containsExactly("item1", "item2", "item3");
        assertThat(response.getPage()).isEqualTo(0);
        assertThat(response.getSize()).isEqualTo(10);
        assertThat(response.getTotalElements()).isEqualTo(3L);
        assertThat(response.getTotalPages()).isEqualTo(1);
        assertThat(response.isFirst()).isTrue();
        assertThat(response.isLast()).isTrue();
    }

    @Test
    @DisplayName("Should convert elements with converter function")
    void testOfPageWithConverter() {
        List<Integer> numbers = List.of(1, 2, 3);
        Page<Integer> page = new PageImpl<>(numbers, PageRequest.of(0, 10), 3);

        PageResponse<String> response = PageResponse.of(page, Object::toString);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).containsExactly("1", "2", "3");
        assertThat(response.getTotalElements()).isEqualTo(3L);
    }

    @Test
    @DisplayName("Should handle empty page properly")
    void testEmptyPage() {
        Page<String> emptyPage = new PageImpl<>(Collections.emptyList(), PageRequest.of(0, 10), 0);

        PageResponse<String> response = PageResponse.of(emptyPage);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEmpty();
        assertThat(response.getTotalElements()).isEqualTo(0L);
        assertThat(response.getTotalPages()).isEqualTo(0);
    }
}
