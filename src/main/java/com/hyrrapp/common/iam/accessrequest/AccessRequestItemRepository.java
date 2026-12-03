package com.hyrrapp.common.iam.accessrequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface AccessRequestItemRepository extends JpaRepository<AccessRequestItemEntity, Long> {
    List<AccessRequestItemEntity> findByRequestIdOrderByIdAsc(Long requestId);
    void deleteByRequestId(Long requestId);
}
