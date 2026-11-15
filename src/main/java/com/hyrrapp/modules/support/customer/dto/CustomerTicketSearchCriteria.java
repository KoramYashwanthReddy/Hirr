package com.hyrrapp.modules.support.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerTicketSearchCriteria {
    private String query;
    private String status;
    private String category;
    private String priority;
    private String companyId;
    private Instant dateFrom;
    private Instant dateTo;
    private String sortField;
    private String sortDirection;
    private int page;
    private int size;
}

