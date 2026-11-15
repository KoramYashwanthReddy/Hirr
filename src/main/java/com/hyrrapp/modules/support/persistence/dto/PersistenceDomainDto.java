package com.hyrrapp.modules.support.persistence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PersistenceDomainDto {
    private String domainId;
    private String name;
    private String authoritativeOwner;
    private String currentLocation;
    private String isolationModel;
    private List<String> ownedTables;
    private List<String> primaryWriters;
    private List<String> permittedReaders;
    private String prohibitedAccess;
    private String crossDomainIntegration;
    private String dataSensitivity;
    private String status;
}

