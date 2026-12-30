package com.pbl6.music.repository;

import com.pbl6.music.entity.CreditAccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CreditAccountRepository extends JpaRepository<CreditAccountEntity, UUID> {

    /** Returns 0 when the balance is too low, so check and update are one atomic step. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        update CreditAccountEntity a set a.balance = a.balance - :amount
        where a.userId = :userId and a.balance >= :amount
        """)
    int withdraw(UUID userId, int amount);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update CreditAccountEntity a set a.balance = a.balance + :amount where a.userId = :userId")
    int deposit(UUID userId, int amount);
}
