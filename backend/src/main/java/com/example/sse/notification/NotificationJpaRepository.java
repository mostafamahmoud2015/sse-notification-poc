package com.example.sse.notification;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface NotificationJpaRepository extends JpaRepository<Notification, Long> {

    @Query("select n from Notification n where n.recipientId = :recipientId order by n.createdAt desc")
    List<Notification> findRecentForRecipient(long recipientId, Pageable pageable);

    long countByRecipientIdAndReadIsFalse(long recipientId);
}
