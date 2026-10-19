package com.hyrrapp.modules.user.service;

public interface ProfileDocumentStorageService {

    String storeDocument(Long userId, String originalFilename, byte[] content);

    byte[] retrieveDocument(String storageReference);

    boolean exists(String storageReference);

    void deleteDocument(String storageReference);
}
