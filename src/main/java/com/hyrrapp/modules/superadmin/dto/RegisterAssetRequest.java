package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterAssetRequest {

    @NotBlank(message = "Asset key is mandatory")
    private String assetKey;

    @NotBlank(message = "Asset name is mandatory")
    private String assetName;

    @NotBlank(message = "Content type is mandatory")
    private String contentType;

    private Long fileSizeBytes;
    private String storagePath;
    private String publicUrl;
}
