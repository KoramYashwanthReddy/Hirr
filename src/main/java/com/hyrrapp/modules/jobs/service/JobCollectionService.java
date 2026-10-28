package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.modules.jobs.dto.CreateJobCollectionRequest;
import com.hyrrapp.modules.jobs.dto.JobCollectionDto;
import com.hyrrapp.modules.jobs.dto.JobStarredItemDto;
import com.hyrrapp.modules.jobs.dto.UpdateJobCollectionRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobCollectionService {

    JobCollectionDto createCollection(Long userId, CreateJobCollectionRequest request);

    List<JobCollectionDto> getUserCollections(Long userId);

    JobCollectionDto getCollectionDetails(Long userId, Long collectionId);

    Page<JobStarredItemDto> getCollectionJobs(Long userId, Long collectionId, Pageable pageable);

    JobCollectionDto updateCollection(Long userId, Long collectionId, UpdateJobCollectionRequest request);

    void deleteCollection(Long userId, Long collectionId);

    void addJobToCollection(Long userId, Long collectionId, Long jobId);

    void removeJobFromCollection(Long userId, Long collectionId, Long jobId);
}
