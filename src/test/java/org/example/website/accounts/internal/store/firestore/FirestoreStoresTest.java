package org.example.website.accounts.internal.store.firestore;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.example.website.accounts.internal.store.AccountStoresContract;
import org.example.website.accounts.internal.store.RecoveryTokenRepository;
import org.example.website.accounts.internal.store.SessionRepository;
import org.example.website.accounts.internal.store.UserRepository;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * The Firestore stores against the Firestore emulator (ARC-6). They need it: start it with {@code
 * scripts/firestore-emulator.sh} and set FIRESTORE_EMULATOR_HOST (the script says how). The
 * pipeline does the same. Without the variable these tests are skipped.
 */
@QuarkusTest
@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirestoreStoresTest extends AccountStoresContract {

    @Inject FirestoreUsers users;
    @Inject FirestoreSessions sessions;
    @Inject FirestoreRecoveryTokens recoveryTokens;

    @Override
    public UserRepository users() {
        return users;
    }

    @Override
    public SessionRepository sessions() {
        return sessions;
    }

    @Override
    public RecoveryTokenRepository recoveryTokens() {
        return recoveryTokens;
    }
}
