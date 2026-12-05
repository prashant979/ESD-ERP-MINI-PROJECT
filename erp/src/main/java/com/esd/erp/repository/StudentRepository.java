package com.esd.erp.repository;

import com.esd.erp.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface StudentRepository extends JpaRepository<Student, Long> {

    /**
     * Students eligible for an offer, plus the optional UI filters.
     *
     * Offer rules:
     *   anyDomain = true  -> offer has no domain rule, otherwise student's domain must be in domainIds
     *   anySpec   = true  -> offer has no specialisation rule, otherwise student's spec must be in specIds
     *   minGrade  = null  -> no grade cut-off
     * UI filters (all optional): filterGrade, filterDomainId, filterSpecId, search.
     *
     * LEFT JOIN on specialisation so students without one are kept when the offer has no spec rule.
     * When a collection would be empty, the service passes a dummy list (-1) because "IN ()" is invalid SQL.
     */
    @Query("""
            select s from Student s
              join fetch s.domain d
              left join fetch s.specialisation sp
             where (:anyDomain = true or d.id in :domainIds)
               and (:anySpec = true or sp.id in :specIds)
               and (:minGrade is null or s.cgpa >= :minGrade)
               and (:filterGrade is null or s.cgpa >= :filterGrade)
               and (:filterDomainId is null or d.id = :filterDomainId)
               and (:filterSpecId is null or sp.id = :filterSpecId)
               and (lower(s.rollNumber) like :search
                    or lower(s.firstName) like :search
                    or lower(coalesce(s.lastName, '')) like :search)
             order by s.cgpa desc, s.rollNumber asc
            """)
    List<Student> findEligible(@Param("anyDomain") boolean anyDomain,
                               @Param("domainIds") Collection<Long> domainIds,
                               @Param("anySpec") boolean anySpec,
                               @Param("specIds") Collection<Long> specIds,
                               @Param("minGrade") BigDecimal minGrade,
                               @Param("filterGrade") BigDecimal filterGrade,
                               @Param("filterDomainId") Long filterDomainId,
                               @Param("filterSpecId") Long filterSpecId,
                               @Param("search") String search);

    @Query("""
            select s from Student s
              join fetch s.domain
              left join fetch s.specialisation
             where s.id in :ids
            """)
    List<Student> findAllWithDetailsByIdIn(@Param("ids") Collection<Long> ids);
}
