package com.esd.erp.repository;

import com.esd.erp.entity.ApplicationStatus;
import com.esd.erp.entity.PlacementStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PlacementStudentRepository extends JpaRepository<PlacementStudent, Long> {

    List<PlacementStudent> findByPlacementId(Long placementId);

    Optional<PlacementStudent> findByPlacementIdAndStudentId(Long placementId, Long studentId);

    long countByPlacementIdAndStatus(Long placementId, ApplicationStatus status);

    long countByPlacementIdAndAppliedAtIsNotNull(Long placementId);

    /** Students (from the given ids) already SELECTED for some OTHER offer. */
    @Query("""
            select ps from PlacementStudent ps
              join fetch ps.placement p
              join fetch p.organisation
             where ps.student.id in :studentIds
               and ps.status = com.esd.erp.entity.ApplicationStatus.SELECTED
               and p.id <> :placementId
            """)
    List<PlacementStudent> findSelectedElsewhere(@Param("studentIds") Collection<Long> studentIds,
                                                 @Param("placementId") Long placementId);

    /** Students who applied to an offer, with the optional UI filters. */
    @Query("""
            select ps from PlacementStudent ps
              join fetch ps.student s
              join fetch s.domain d
              left join fetch s.specialisation sp
             where ps.placement.id = :placementId
               and ps.appliedAt is not null
               and (:filterGrade is null or s.cgpa >= :filterGrade)
               and (:filterDomainId is null or d.id = :filterDomainId)
               and (:filterSpecId is null or sp.id = :filterSpecId)
               and (:status is null or ps.status = :status)
               and (lower(s.rollNumber) like :search
                    or lower(s.firstName) like :search
                    or lower(coalesce(s.lastName, '')) like :search)
             order by s.cgpa desc, s.rollNumber asc
            """)
    List<PlacementStudent> findApplicants(@Param("placementId") Long placementId,
                                          @Param("filterGrade") BigDecimal filterGrade,
                                          @Param("filterDomainId") Long filterDomainId,
                                          @Param("filterSpecId") Long filterSpecId,
                                          @Param("status") ApplicationStatus status,
                                          @Param("search") String search);
}
