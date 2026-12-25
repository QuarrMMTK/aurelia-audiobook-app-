package com.yourapp.audiobook.subscription;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VipPackageRepository extends JpaRepository<VipPackage, UUID> {

    List<VipPackage> findByActiveTrueOrderByPriceCentsAsc();

    Optional<VipPackage> findByCode(String code);
}
