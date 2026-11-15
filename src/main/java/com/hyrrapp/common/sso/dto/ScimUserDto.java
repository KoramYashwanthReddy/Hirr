package com.hyrrapp.common.sso.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ScimUserDto {
    @Builder.Default
    private List<String> schemas = List.of("urn:ietf:params:scim:schemas:core:2.0:User");

    private String id;
    private String externalId;
    private String userName;
    private ScimName name;
    private List<ScimEmail> emails;
    private Boolean active;
    private List<String> groups;
    private Map<String, Object> meta;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScimName {
        private String formatted;
        private String familyName;
        private String givenName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScimEmail {
        private String value;
        private String type;
        private Boolean primary;
    }
}

