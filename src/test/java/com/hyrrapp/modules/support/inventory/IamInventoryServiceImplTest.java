package com.hyrrapp.modules.support.inventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.inventory.dto.IamInventoryDtos;
import com.hyrrapp.modules.support.inventory.entity.IamInventorySnapshotEntity;
import com.hyrrapp.modules.support.inventory.repository.IamInventorySnapshotRepository;
import com.hyrrapp.modules.support.inventory.service.impl.IamInventoryServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IamInventoryServiceImplTest {
    private final IamInventorySnapshotRepository repository = mock(IamInventorySnapshotRepository.class);
    private final IamInventoryServiceImpl service = new IamInventoryServiceImpl(repository, new ObjectMapper());

    @Test
    void publishesOnlyCompleteManifests() {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        IamInventoryDtos.ManifestRequest request = new IamInventoryDtos.ManifestRequest(
                "2.0", "hyrrapp", "core-backend", "build-1", "abc123", "M02-1.0", "source-analysis", "COMPLETE",
                List.of(new IamInventoryDtos.InventoryItem("role-1", "ROLE", "ADMIN", "auth", "auth", "Role.java", "GLOBAL", "CURRENT_UNVERIFIED", "STRUCTURED_SOURCE", "source", "Module 02")),
                List.of(), List.of(), List.of());
        IamInventoryDtos.SnapshotDetails details = service.ingest("tester", request);
        assertEquals("PUBLISHED", details.summary().publicationStatus());
        assertEquals(1, details.items().size());
        verify(repository).save(any(IamInventorySnapshotEntity.class));
    }

    @Test
    void doesNotExposeAStaleSnapshotAsCurrent() {
        when(repository.findFirstByPublicationStatusOrderByCreatedAtDesc("PUBLISHED")).thenReturn(Optional.empty());
        assertEquals("NO_SNAPSHOT", service.getCurrent().summary().publicationStatus());
    }
}
