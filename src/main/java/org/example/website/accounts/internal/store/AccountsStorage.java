package org.example.website.accounts.internal.store;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.example.website.accounts.internal.store.firestore.FirestoreAttempts;
import org.example.website.accounts.internal.store.firestore.FirestoreRecoveryTokens;
import org.example.website.accounts.internal.store.firestore.FirestoreSessions;
import org.example.website.accounts.internal.store.firestore.FirestoreUsers;
import org.example.website.accounts.internal.store.memory.InMemoryStorage;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;

/**
 * Chooses where accounts are stored (ARC-6): Firestore, or the in-memory stores when {@code
 * STORAGE=memory} (tests, development, the container smoke test). A real deployment never uses
 * memory. The rest of the component only knows the repository interfaces.
 */
@ApplicationScoped
public class AccountsStorage {

    @Inject PlatformConfig config;
    @Inject InMemoryStorage memory;
    @Inject FirestoreUsers firestoreUsers;
    @Inject FirestoreSessions firestoreSessions;
    @Inject FirestoreRecoveryTokens firestoreRecoveryTokens;
    @Inject FirestoreAttempts firestoreAttempts;

    @Produces
    @ApplicationScoped
    UserRepository users() {
        return config.storage() == Storage.MEMORY ? memory : firestoreUsers;
    }

    @Produces
    @ApplicationScoped
    SessionRepository sessions() {
        return config.storage() == Storage.MEMORY ? memory : firestoreSessions;
    }

    @Produces
    @ApplicationScoped
    RecoveryTokenRepository recoveryTokens() {
        return config.storage() == Storage.MEMORY ? memory : firestoreRecoveryTokens;
    }

    @Produces
    @ApplicationScoped
    AttemptStore attempts() {
        return config.storage() == Storage.MEMORY ? memory : firestoreAttempts;
    }
}
