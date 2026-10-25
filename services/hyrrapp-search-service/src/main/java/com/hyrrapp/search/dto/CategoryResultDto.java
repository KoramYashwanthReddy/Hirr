package com.hyrrapp.search.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryResultDto {
    private long total;
    private int page;
    private int size;
    private List<?> items;
}
