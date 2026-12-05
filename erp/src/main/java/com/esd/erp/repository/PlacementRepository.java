package com.esd.erp.repository;

import com.esd.erp.entity.Placement;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PlacementRepository extends JpaRepository<Placement, Long> {

    @Query("""
            select distinct p from Placement p
              join fetch p.organisation
              left join fetch p.domains
              left join fetch p.specialisations
             order by p.createdAt desc, p.id desc
            """)
    List<Placement> findAllWithDetails();

    @Query("""
            select p from Placement p
              join fetch p.organisation
              left join fetch p.domains
              left join fetch p.specialisations
             where p.id = :id
            """)
    Optional<Placement> findByIdWithDetails(@Param("id") Long id);

    /**
     * Locks the offer row (SELECT ... FOR UPDATE) during selection so two
     * Outreach employees cannot both fill the last seat at the same time.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Placement p where p.id = :id")
    Optional<Placement> findByIdForUpdate(@Param("id") Long id);
}
