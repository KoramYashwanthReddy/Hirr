package com.hyrrapp.template.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.template.dto.CreateTemplateItemRequest;
import com.hyrrapp.template.dto.TemplateItemDto;
import com.hyrrapp.template.service.TemplateItemService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class TemplateItemServiceImpl implements TemplateItemService {

    // Demonstrates tenant-isolated in-memory datastore for template purposes
    private final Map<Long, Map<String, TemplateItemDto>> tenantDatastore = new ConcurrentHashMap<>();

    @Override
    public TemplateItemDto createItem(Long tenantId, CreateTemplateItemRequest request) {
        log.info("Creating template item for tenant {}: {}", tenantId, request.getName());
        String id = UUID.randomUUID().toString();

        TemplateItemDto item = TemplateItemDto.builder()
                .id(id)
                .tenantId(tenantId)
                .name(request.getName())
                .description(request.getDescription())
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();

        tenantDatastore.computeIfAbsent(tenantId != null ? tenantId : 0L, k -> new ConcurrentHashMap<>())
                .put(id, item);

        return item;
    }

    @Override
    public TemplateItemDto getItemById(Long tenantId, String id) {
        Map<String, TemplateItemDto> items = tenantDatastore.get(tenantId != null ? tenantId : 0L);
        if (items == null || !items.containsKey(id)) {
            throw new ResourceNotFoundException("Template item with ID '" + id + "' not found for tenant " + tenantId);
        }
        return items.get(id);
    }

    @Override
    public List<TemplateItemDto> listItems(Long tenantId) {
        Map<String, TemplateItemDto> items = tenantDatastore.get(tenantId != null ? tenantId : 0L);
        if (items == null) {
            return List.of();
        }
        return new ArrayList<>(items.values());
    }
}

