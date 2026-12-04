package org.example.website.accounts.internal.users;

import io.quarkus.arc.profile.IfBuildProfile;
import io.quarkus.runtime.StartupEvent;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.interceptor.Interceptor;

/**
 * Sets up the master account when the application starts, in development and tests only, so there
 * is someone to log in with. A production build does not contain this bean: there the master
 * account is only set up by the master-setup job, once per deployment (USR-15, HOS-19), and the
 * website never has the master settings (USR-14).
 */
@ApplicationScoped
@IfBuildProfile(anyOf = {"dev", "test"})
class LocalMasterAccount {

    @Inject MasterAccountSetup setup;

    // After the configuration checks of the components (the default observer priority)
    void onStart(@Observes @Priority(Interceptor.Priority.APPLICATION + 1000) StartupEvent event) {
        setup.ensureMasterAccount();
    }
}
