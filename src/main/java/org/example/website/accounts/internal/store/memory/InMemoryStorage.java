package org.example.website.accounts.internal.store.memory;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Typed;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.example.website.accounts.api.users.Role;
import org.example.website.accounts.internal.store.RecoveryTokenRecord;
import org.example.website.accounts.internal.store.RecoveryTokenRepository;
import org.example.website.accounts.internal.store.SessionRecord;
import org.example.website.accounts.internal.store.SessionRepository;
import org.example.website.accounts.internal.store.UserRecord;
import org.example.website.accounts.internal.store.UserRepository;

/**
 * The in-memory stores for tests and local work (ARC-6). They lose everything when the application
 * stops, so they are only used with {@code STORAGE=memory}: tests, development and the container
 * smoke test, never a real deployment.
 */
@ApplicationScoped
// Reached through AccountsStorage, which chooses between this and Firestore
@Typed(InMemoryStorage.class)
public class InMemoryStorage implements UserRepository, SessionRepository, RecoveryTokenRepository {

    private final Map<UUID, UserRecord> users = new ConcurrentHashMap<>();
    private final Map<String, UUID> userIdByEmail = new ConcurrentHashMap<>();
    private final Map<String, SessionRecord> sessions = new ConcurrentHashMap<>();

    private final Map<String, RecoveryTokenRecord> recoveryTokens = new ConcurrentHashMap<>();

    // Users

    @Override
    public Optional<UserRecord> findByEmail(String normalizedEmail) {
        UUID id = userIdByEmail.get(normalizedEmail);
        return id == null ? Optional.empty() : Optional.ofNullable(users.get(id));
    }

    @Override
    public Optional<UserRecord> findById(UUID id) {
        return Optional.ofNullable(users.get(id));
    }

    @Override
    public List<UserRecord> findAll() {
        return new ArrayList<>(users.values());
    }

    @Override
    public List<UserRecord> findByRoles(Set<Role> roles) {
        return users.values().stream().filter(user -> roles.contains(user.role())).toList();
    }

    @Override
    public boolean insertIfEmailFree(UserRecord user) {
        if (userIdByEmail.putIfAbsent(user.email(), user.id()) != null) {
            return false;
        }
        users.put(user.id(), user);
        return true;
    }

    @Override
    public void update(UserRecord user) {
        users.replace(user.id(), user);
    }

    @Override
    public void delete(UUID id) {
        UserRecord removed = users.remove(id);
        if (removed != null) {
            userIdByEmail.remove(removed.email());
        }
    }

    // Sessions

    @Override
    public void save(SessionRecord session) {
        sessions.put(session.tokenHash(), session);
    }

    @Override
    public Optional<SessionRecord> findByTokenHash(String tokenHash) {
        return Optional.ofNullable(sessions.get(tokenHash));
    }

    @Override
    public void delete(String tokenHash) {
        sessions.remove(tokenHash);
    }

    @Override
    public void deleteAllForUser(UUID userId) {
        sessions.values().removeIf(session -> session.userId().equals(userId));
    }

    // Recovery links

    @Override
    public void save(RecoveryTokenRecord token) {
        recoveryTokens.put(token.tokenHash(), token);
    }

    @Override
    public Optional<RecoveryTokenRecord> findByHash(String tokenHash) {
        return Optional.ofNullable(recoveryTokens.get(tokenHash));
    }

    @Override
    public void deleteByHash(String tokenHash) {
        recoveryTokens.remove(tokenHash);
    }

    @Override
    public void deleteForUser(UUID userId) {
        recoveryTokens.values().removeIf(token -> token.userId().equals(userId));
    }
}
