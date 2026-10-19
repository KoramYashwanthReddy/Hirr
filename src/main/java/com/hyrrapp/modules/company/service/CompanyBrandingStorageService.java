package com.hyrrapp.modules.company.service;

public interface CompanyBrandingStorageService {

    /**
     * Store a validated branding asset (logo, banner, media)
     *
     * @param companyId         target company ID
     * @param assetType         category: logo, banner, media
     * @param originalFilename  original client filename
     * @param content           file byte array
     * @return relative storage reference
     */
    String storeAsset(Long companyId, String assetType, String originalFilename, byte[] content);

    /**
     * Retrieve branding asset content by relative storage reference
     *
     * @param storageReference relative storage path
     * @return raw binary content
     */
    byte[] retrieveAsset(String storageReference);

    /**
     * Delete an asset from storage by reference
     *
     * @param storageReference relative storage path
     * @return true if deleted or did not exist
     */
    boolean deleteAsset(String storageReference);

    /**
     * Verify if an asset exists in storage
     *
     * @param storageReference relative storage path
     * @return true if file exists and is readable
     */
    boolean exists(String storageReference);
}
