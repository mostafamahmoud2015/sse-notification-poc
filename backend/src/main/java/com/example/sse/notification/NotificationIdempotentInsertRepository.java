package com.example.sse.notification;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Idempotent INSERT using PostgreSQL ON CONFLICT DO NOTHING RETURNING id.
 * <p>
 * Why native SQL: JPA merge/save cannot express "insert or skip" with a reliable "was inserted?"
 * signal in one round trip. RETURNING yields zero rows on conflict, which we use to suppress SSE.
 * <p>
 * Duplicate prevention at DB level works across all backend instances without Redis/Kafka.
 */
@Repository
public class NotificationIdempotentInsertRepository {

    private static final String INSERT =
            """
            INSERT INTO notification (event_key, recipient_id, title, message, created_at, reference_type, reference_id, is_read)
            VALUES (:eventKey, :recipientId, :title, :message, :createdAt, :referenceType, :referenceId, FALSE)
            ON CONFLICT (event_key) DO NOTHING
            RETURNING id
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public NotificationIdempotentInsertRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @return the new row id if inserted; empty if another instance (or same instance) already inserted the same event_key.
     */
    public Optional<Long> insertIfAbsent(
            String eventKey,
            long recipientId,
            String title,
            String message,
            Instant createdAt,
            String referenceType,
            Long referenceId
    ) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("eventKey", eventKey)
                .addValue("recipientId", recipientId)
                .addValue("title", title)
                .addValue("message", message)
                .addValue("createdAt", Timestamp.from(createdAt))
                .addValue("referenceType", referenceType)
                .addValue("referenceId", referenceId);

        List<Long> ids = jdbc.query(INSERT, p, (rs, rowNum) -> rs.getLong("id"));
        return ids.stream().findFirst();
    }
}
