package com.hyrrapp.common.sso.controller;

import com.hyrrapp.common.sso.dto.ScimListResponse;
import com.hyrrapp.common.sso.dto.ScimServiceProviderConfigDto;
import com.hyrrapp.common.sso.dto.ScimUserDto;
import com.hyrrapp.common.sso.entity.SsoScimCredentialEntity;
import com.hyrrapp.common.sso.service.EnterpriseSsoService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/scim/v2")
@RequiredArgsConstructor
public class ScimProvisioningController {

    private final EnterpriseSsoService ssoService;

    @GetMapping("/ServiceProviderConfig")
    public ResponseEntity<ScimServiceProviderConfigDto> getServiceProviderConfig() {
        return ResponseEntity.ok(ssoService.scimGetServiceProviderConfig());
    }

    @GetMapping("/Users")
    public ResponseEntity<ScimListResponse<ScimUserDto>> getUsers(
            @RequestParam(value = "filter", required = false) String filter,
            @RequestParam(value = "startIndex", required = false) Integer startIndex,
            @RequestParam(value = "count", required = false) Integer count,
            HttpServletRequest request) {
        SsoScimCredentialEntity credential = authenticateScimRequest(request);
        ScimListResponse<ScimUserDto> response = ssoService.scimGetUsers(filter, startIndex, count, credential.getCompanyId());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/Users/{id}")
    public ResponseEntity<ScimUserDto> getUser(
            @PathVariable("id") String id,
            HttpServletRequest request) {
        SsoScimCredentialEntity credential = authenticateScimRequest(request);
        ScimUserDto user = ssoService.scimGetUser(id, credential.getCompanyId());
        return ResponseEntity.ok(user);
    }

    @PostMapping("/Users")
    public ResponseEntity<ScimUserDto> createUser(
            @RequestBody ScimUserDto userDto,
            HttpServletRequest request) {
        SsoScimCredentialEntity credential = authenticateScimRequest(request);
        ScimUserDto created = ssoService.scimCreateUser(userDto, credential.getCompanyId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/Users/{id}")
    public ResponseEntity<ScimUserDto> patchUser(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> patchRequest,
            HttpServletRequest request) {
        SsoScimCredentialEntity credential = authenticateScimRequest(request);
        ScimUserDto patched = ssoService.scimPatchUser(id, patchRequest, credential.getCompanyId());
        return ResponseEntity.ok(patched);
    }

    private SsoScimCredentialEntity authenticateScimRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new SecurityException("SCIM 2.0 requests require Authorization: Bearer <token>");
        }
        String token = authHeader.substring(7);
        return ssoService.validateScimBearerToken(token);
    }
}

