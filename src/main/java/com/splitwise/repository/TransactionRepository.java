package com.splitwise.repository;

import com.splitwise.model.Transaction;
import com.splitwise.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /** All transactions where this user was the payer */
    List<Transaction> findByPayer(User payer);

    /** All transactions where this user was a participant */
    @Query("SELECT t FROM Transaction t JOIN t.participants p WHERE p = :user")
    List<Transaction> findByParticipant(@Param("user") User user);

    /** Sum of amounts paid by a user */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE t.payer = :user")
    BigDecimal sumAmountPaidByUser(@Param("user") User user);
}
