package com.hyrrapp.modules.calendar.security;

public interface TokenEncryptionService {

    String encrypt(String plainText);

    String decrypt(String cipherText);
}
