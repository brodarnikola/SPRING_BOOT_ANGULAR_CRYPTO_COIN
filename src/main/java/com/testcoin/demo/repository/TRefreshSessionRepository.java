package com.testcoin.demo.repository;

import com.testcoin.demo.model.TRefreshSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface TRefreshSessionRepository extends JpaRepository<TRefreshSession, UUID> {

    /** Locks the row, so two requests can't both use the same refresh token. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from TRefreshSession s where s.id = :id")
    Optional<TRefreshSession> findByIdForUpdate(UUID id);

    @Modifying
    @Query("delete from TRefreshSession s where s.id = :id")
    void deleteSession(UUID id);

    @Modifying
    @Query("delete from TRefreshSession s where s.expiresAt < :time")
    void deleteExpiredBefore(Instant time);
}
