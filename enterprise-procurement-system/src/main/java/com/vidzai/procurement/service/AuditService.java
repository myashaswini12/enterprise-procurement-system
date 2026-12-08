package com.vidzai.procurement.service;

import com.vidzai.procurement.model.AuditLog;
import com.vidzai.procurement.model.User;
import com.vidzai.procurement.repository.AuditLogRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.util.List;

/** Writes the audit trail. Other services just call audit.log(...). */
@Service
public class AuditService {

    private final AuditLogRepository logs;
    private final UserRepository users;

    public AuditService(AuditLogRepository logs, UserRepository users) {
        this.logs = logs;
        this.users = users;
    }

    /** Logs an action done by the user who is currently logged in (read from the JWT token). */
    public void log(String action, String entityType, Long entityId, String details) {
        String who = "system";
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long userId) {
            who = users.findById(userId)
                    .map(u -> u.getName() + " (" + u.getRole() + ")")
                    .orElse("user " + userId);
        }
        logs.save(new AuditLog(who, action, entityType, entityId, details));
    }

    /** Used at login, when there is no token yet. */
    public void logAs(User user, String action, String details) {
        logs.save(new AuditLog(user.getName() + " (" + user.getRole() + ")", action, "User", user.getId(), details));
    }

    public List<AuditLog> latest() { return logs.findTop200ByOrderByIdDesc(); }
}
