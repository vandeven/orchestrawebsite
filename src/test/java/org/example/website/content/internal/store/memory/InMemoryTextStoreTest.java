package org.example.website.content.internal.store.memory;

import org.example.website.content.internal.store.TextRepository;
import org.example.website.content.internal.store.TextStoreContract;

/** The in-memory store passes the same cases as the Firestore one (ARC-6). */
class InMemoryTextStoreTest extends TextStoreContract {

    private final InMemoryTexts store = new InMemoryTexts();

    @Override
    protected TextRepository texts() {
        return store;
    }

    @Override
    protected void reset() {
        // a new store for every case
    }
}
