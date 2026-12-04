package org.example.website.platform.internal.database;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.Firestore;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.lang.reflect.Proxy;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponse.Status;
import org.example.website.platform.api.PlatformConfig;
import org.example.website.platform.api.PlatformConfig.Storage;
import org.example.website.platform.api.database.Database;
import org.example.website.platform.api.errors.ServiceUnavailable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * HOS-6: a version that cannot reach Firestore is not ready, so it never gets traffic. The first
 * tests need no database; the last one reads from the Firestore emulator.
 */
@QuarkusTest
class DatabaseReadinessTest {

    /** The platform settings with only the storage, the one setting the check reads. */
    private static PlatformConfig storage(Storage storage) {
        return (PlatformConfig)
                Proxy.newProxyInstance(
                        PlatformConfig.class.getClassLoader(),
                        new Class<?>[] {PlatformConfig.class},
                        (proxy, method, args) -> {
                            assertEquals("storage", method.getName());
                            return storage;
                        });
    }

    @Inject Database real;

    private static HealthCheckResponse run(Storage storage, Database database) {
        DatabaseReadiness readiness = new DatabaseReadiness();
        readiness.config = storage(storage);
        readiness.database = database;
        return readiness.call();
    }

    /** A database that fails as soon as it is used, like one that cannot be reached. */
    private static Database broken() {
        return new Database() {
            @Override
            public Firestore firestore() {
                throw new ServiceUnavailable("no connection");
            }

            @Override
            public <T> T await(ApiFuture<T> future) {
                throw new ServiceUnavailable("no connection");
            }
        };
    }

    @Test
    void withMemoryStorageTheApplicationIsReadyWithoutTouchingTheDatabase() {
        HealthCheckResponse response = run(Storage.MEMORY, broken());
        assertEquals(Status.UP, response.getStatus());
        assertEquals("database", response.getName());
    }

    @Test
    void whenTheDatabaseCannotBeReachedTheApplicationIsNotReady() {
        assertEquals(Status.DOWN, run(Storage.CLOUD, broken()).getStatus());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
    void aWorkingDatabaseIsReady() {
        assertEquals(Status.UP, run(Storage.CLOUD, real).getStatus());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
    void aReadThatFailsMeansNotReady() {
        Database failing =
                new Database() {
                    @Override
                    public Firestore firestore() {
                        return real.firestore();
                    }

                    @Override
                    public <T> T await(ApiFuture<T> future) {
                        throw new ServiceUnavailable("read failed");
                    }
                };
        assertEquals(Status.DOWN, run(Storage.CLOUD, failing).getStatus());
    }
}
