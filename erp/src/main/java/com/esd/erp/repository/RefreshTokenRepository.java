package com.esd.erp.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.esd.erp.entity.RefreshToken;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, Long> {

	@Query("""
		    SELECT r FROM RefreshToken r
		    JOIN FETCH r.employee
		    WHERE r.tokenHash = :tokenHash
		""")
    Optional<RefreshToken> findByTokenHash(String tokenHash);
}