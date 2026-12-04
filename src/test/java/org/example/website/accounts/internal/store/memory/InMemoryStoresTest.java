package org.example.website.accounts.internal.store.memory;

import org.example.website.accounts.internal.store.AccountStoresContract;
import org.example.website.accounts.internal.store.RecoveryTokenRepository;
import org.example.website.accounts.internal.store.SessionRepository;
import org.example.website.accounts.internal.store.UserRepository;

/** The in-memory stores pass the same cases as the Firestore ones (ARC-6). */
class InMemoryStoresTest extends AccountStoresContract {

    private final InMemoryStorage storage = new InMemoryStorage();

    @Override
    public UserRepository users() {
        return storage;
    }

    @Override
    public SessionRepository sessions() {
        return storage;
    }

    @Override
    public RecoveryTokenRepository recoveryTokens() {
        return storage;
    }
}
