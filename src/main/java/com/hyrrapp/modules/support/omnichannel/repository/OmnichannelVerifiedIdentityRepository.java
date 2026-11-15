package com.hyrrapp.modules.support.omnichannel.repository;

import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelVerifiedIdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OmnichannelVerifiedIdentityRepository extends JpaRepository<OmnichannelVerifiedIdentityEntity, Long> {
    Optional<OmnichannelVerifiedIdentityEntity> findByIdentityId(String identityId);
    Optional<OmnichannelVerifiedIdentityEntity> findByChannelIdAndExternalEndpointIgnoreCase(String channelId, String externalEndpoint);
    List<OmnichannelVerifiedIdentityEntity> findByUserId(Long userId);
}

