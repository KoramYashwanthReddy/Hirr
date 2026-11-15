package com.hyrrapp.modules.support.omnichannel.repository;

import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelChannelConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OmnichannelChannelConfigRepository extends JpaRepository<OmnichannelChannelConfigEntity, Long> {
    Optional<OmnichannelChannelConfigEntity> findByChannelId(String channelId);
}

