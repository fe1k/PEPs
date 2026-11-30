package peps.peps_back.dto;

import java.time.LocalDateTime;
import peps.peps_back.domain.AuditLog;
import peps.peps_back.domain.User;

/**
 * Data Transfer Object representing a security or operational
 * {@link AuditLog} entry with flattened actor metadata.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class AuditLogDTO {

    private Integer logId;
    private String action;
    private String entityType;
    private Integer entityId;
    private String details;
    private LocalDateTime loggedAt;
    private Integer userId;
    private String userLogin;

    /**
     * Default constructor for Jackson deserialization.
     */
    public AuditLogDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param logId      unique audit log identifier
     * @param action     action code (e.g., {@code LOGIN}, {@code UPDATE_CONFIG}, {@code EXPORT_CSV})
     * @param entityType optional target domain entity name
     * @param entityId   optional target domain entity primary key
     * @param details    human-readable event summary
     * @param loggedAt   timestamp when the event was recorded
     * @param userId     optional actor user ID ({@code null} for system-generated events)
     * @param userLogin  optional actor login ({@code null} for system-generated events)
     */
    public AuditLogDTO(
            Integer logId,
            String action,
            String entityType,
            Integer entityId,
            String details,
            LocalDateTime loggedAt,
            Integer userId,
            String userLogin) {
        this.logId = logId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
        this.loggedAt = loggedAt;
        this.userId = userId;
        this.userLogin = userLogin;
    }

    /**
     * Maps an {@link AuditLog} domain entity into a flat {@link AuditLogDTO}.
     *
     * @param log domain entity to project
     * @return mapped DTO, or {@code null} if input is {@code null}
     */
    public static AuditLogDTO fromEntity(AuditLog log) {
        if (log == null) {
            return null;
        }
        User actor = log.getUser();
        return new AuditLogDTO(
                log.getLogId(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getLoggedAt(),
                actor != null ? actor.getUserId() : null,
                actor != null ? actor.getLogin() : null
        );
    }

    public Integer getLogId() {
        return logId;
    }

    public void setLogId(Integer logId) {
        this.logId = logId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public Integer getEntityId() {
        return entityId;
    }

    public void setEntityId(Integer entityId) {
        this.entityId = entityId;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public LocalDateTime getLoggedAt() {
        return loggedAt;
    }

    public void setLoggedAt(LocalDateTime loggedAt) {
        this.loggedAt = loggedAt;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getUserLogin() {
        return userLogin;
    }

    public void setUserLogin(String userLogin) {
        this.userLogin = userLogin;
    }
}