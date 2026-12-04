package org.example.website.accounts.internal;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Set;
import org.example.website.accounts.api.users.AdminContacts;
import org.example.website.accounts.api.users.Role;
import org.example.website.accounts.internal.store.UserRecord;
import org.example.website.accounts.internal.store.UserRepository;

@ApplicationScoped
class AdminContactsImpl implements AdminContacts {

    @Inject UserRepository users;

    @Override
    public List<String> emailAddresses() {
        return users.findByRoles(Set.of(Role.ADMIN, Role.MASTER)).stream()
                .map(UserRecord::email)
                .sorted()
                .toList();
    }
}
