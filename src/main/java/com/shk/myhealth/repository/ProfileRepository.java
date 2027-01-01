package com.shk.myhealth.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.shk.myhealth.entity.Profile;

import jakarta.persistence.LockModeType;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

	Optional<Profile> findByUserId(UUID userId);

	/** Another request that locks the same profile waits until this transaction ends. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Profile> findWithLockByUserId(UUID userId);

	boolean existsByUserId(UUID userId);
}
