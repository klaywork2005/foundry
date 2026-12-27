package com.foundry.backend.repository;

import com.foundry.backend.entity.PhysicalItem;
import com.foundry.backend.entity.PhysicalItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PhysicalItemRepository extends JpaRepository<PhysicalItem, Long> {

    Optional<PhysicalItem> findByItemCode(String itemCode);

    List<PhysicalItem> findByStatus(PhysicalItemStatus status);

    List<PhysicalItem> findByDesignId(Long designId);

    boolean existsByItemCode(String itemCode);

    long countByStatus(PhysicalItemStatus status);

    long countByStatusIn(Collection<PhysicalItemStatus> statuses);
}
