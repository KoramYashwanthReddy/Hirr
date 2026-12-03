package com.hyrrapp.modules.support.inventory.service;

import com.hyrrapp.modules.support.inventory.dto.IamInventoryDtos;

import java.util.List;

public interface IamInventoryService {
    IamInventoryDtos.SnapshotDetails getCurrent();
    List<IamInventoryDtos.SnapshotSummary> getSnapshots();
    IamInventoryDtos.Comparison compareCurrent();
    IamInventoryDtos.SnapshotDetails ingest(String actor, IamInventoryDtos.ManifestRequest request);
}
