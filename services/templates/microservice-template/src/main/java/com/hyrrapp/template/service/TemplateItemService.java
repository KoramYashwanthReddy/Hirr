package com.hyrrapp.template.service;

import com.hyrrapp.template.dto.CreateTemplateItemRequest;
import com.hyrrapp.template.dto.TemplateItemDto;

import java.util.List;

public interface TemplateItemService {

    TemplateItemDto createItem(Long tenantId, CreateTemplateItemRequest request);

    TemplateItemDto getItemById(Long tenantId, String id);

    List<TemplateItemDto> listItems(Long tenantId);
}

