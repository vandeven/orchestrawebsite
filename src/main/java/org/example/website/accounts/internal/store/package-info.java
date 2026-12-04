/**
 * The data and where it is kept (ARC-5, ARC-6): the records (user, session, recovery link), the
 * three repository interfaces, and AccountsStorage, which chooses between the in-memory and the
 * Firestore implementation. The rest of accounts uses only the interfaces.
 */
package org.example.website.accounts.internal.store;
