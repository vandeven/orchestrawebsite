package org.example.website;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HEAD;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import java.util.List;
import java.util.Map;
import org.example.website.platform.api.access.Access;

/** Architecture rules from docs/architecture.md. More rules are added with each component. */
@AnalyzeClasses(
        packages = "org.example.website",
        importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "org.example.website.";

    private static final List<String> COMPONENTS =
            List.of("platform", "audit", "accounts", "content", "songs", "contact", "site");

    /** ARC-4: the components a component may depend on. Everything else is forbidden. */
    private static final Map<String, List<String>> ALLOWED =
            Map.of(
                    "platform", List.of(),
                    "audit", List.of("platform"),
                    "accounts", List.of("platform", "audit"),
                    "content", List.of("platform", "audit", "accounts"),
                    "songs", List.of("platform", "audit", "accounts"),
                    "contact", List.of("platform", "audit", "accounts"),
                    "site", List.of("platform", "accounts", "content", "contact"));

    /** ARC-2: every class is in exactly one of the components. */
    @ArchTest
    static final ArchRule everyClassBelongsToAComponent =
            classes()
                    .that()
                    .resideInAPackage("org.example.website..")
                    .should()
                    .resideInAnyPackage(
                            COMPONENTS.stream().map(c -> ROOT + c + "..").toArray(String[]::new));

    /** ARC-4: dependencies are one-way and only between the allowed components (so no cycles). */
    @ArchTest
    static void componentsOnlyDependOnTheAllowedComponents(JavaClasses classes) {
        for (String component : COMPONENTS) {
            for (String other : COMPONENTS) {
                if (other.equals(component) || ALLOWED.get(component).contains(other)) {
                    continue;
                }
                noClasses()
                        .that()
                        .resideInAPackage(ROOT + component + "..")
                        .should()
                        .dependOnClassesThat()
                        .resideInAPackage(ROOT + other + "..")
                        .as(component + " does not depend on " + other)
                        .allowEmptyShould(true)
                        .check(classes);
            }
        }
    }

    /** ARC-3: another component only uses the api package, never the internal or web packages. */
    @ArchTest
    static void otherComponentsOnlyUseTheApi(JavaClasses classes) {
        for (String component : COMPONENTS) {
            noClasses()
                    .that()
                    .resideOutsideOfPackage(ROOT + component + "..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            ROOT + component + ".internal..", ROOT + component + ".web..")
                    .as("only " + component + " itself uses its internal and web packages")
                    .allowEmptyShould(true)
                    .check(classes);
        }
    }

    /** ARC-3: web classes only call the api of their component, never its implementation. */
    @ArchTest
    static final ArchRule webClassesDoNotUseInternalClasses =
            noClasses()
                    .that()
                    .resideInAPackage("..web..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("..internal..");

    /** ARC-6: the api package depends on nothing of its own component's internal or web code. */
    @ArchTest
    static final ArchRule apiDoesNotDependOnImplementation =
            noClasses()
                    .that()
                    .resideInAPackage("..api..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage("..internal..", "..web..");

    // Inside a component there are no rules (SIM-7): with this few classes one package is easy to
    // read, and package-private classes hide more than layers of packages did.

    /**
     * ARC-6, SIM-4: one class talks to Cloud Storage for every bucket. The components only know
     * {@code ObjectStorage} in the platform api.
     */
    @ArchTest
    static final ArchRule onlyThePlatformStorageUsesCloudStorage =
            noClasses()
                    .that()
                    .resideOutsideOfPackage(ROOT + "platform.internal.storage..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.google.cloud.storage..")
                    .as("only platform internal storage uses the Cloud Storage library");

    private static final DescribedPredicate<JavaMethod> IS_ENDPOINT =
            DescribedPredicate.describe(
                    "an endpoint (a JAX-RS method)",
                    method ->
                            method.isAnnotatedWith(GET.class)
                                    || method.isAnnotatedWith(POST.class)
                                    || method.isAnnotatedWith(PUT.class)
                                    || method.isAnnotatedWith(DELETE.class)
                                    || method.isAnnotatedWith(PATCH.class)
                                    || method.isAnnotatedWith(HEAD.class));

    /** ARC-7: every endpoint has an @Access, on the method or on its class. */
    @ArchTest
    static final ArchRule everyEndpointDeclaresItsAccess =
            methods()
                    .that(IS_ENDPOINT)
                    .should(
                            new ArchCondition<JavaMethod>(
                                    "have @Access on the method or the class") {
                                @Override
                                public void check(JavaMethod method, ConditionEvents events) {
                                    boolean declared =
                                            method.isAnnotatedWith(Access.class)
                                                    || method.getOwner()
                                                            .isAnnotatedWith(Access.class);
                                    if (!declared) {
                                        events.add(
                                                SimpleConditionEvent.violated(
                                                        method,
                                                        method.getFullName() + " has no @Access"));
                                    }
                                }
                            });

    /** The api operations that change data: their names start with one of these words. */
    private static final List<String> CHANGING_OPERATIONS =
            List.of(
                    "delete",
                    "remove",
                    "clear",
                    "make",
                    "add",
                    "edit",
                    "save",
                    "archive",
                    "unarchive");

    /**
     * ARC-17: a web method that answers a {@code GET} or {@code HEAD} never changes data, so a
     * destructive action can never come from a link. It does not call an api operation that changes
     * data, directly or through a method of its own class. Together with the check on cross-site
     * requests this protects every destructive action; the confirmation is the page or the dialog
     * before the {@code POST}.
     */
    @ArchTest
    static final ArchRule getRequestsChangeNothing =
            methods()
                    .that()
                    .areDeclaredInClassesThat()
                    .resideInAPackage("..web..")
                    .and(
                            DescribedPredicate.describe(
                                    "answer a GET or HEAD",
                                    (JavaMethod m) ->
                                            m.isAnnotatedWith(GET.class)
                                                    || m.isAnnotatedWith(HEAD.class)))
                    .should(
                            new ArchCondition<JavaMethod>(
                                    "not call an api operation that changes data") {
                                @Override
                                public void check(JavaMethod method, ConditionEvents events) {
                                    changingCalls(method, new java.util.HashSet<>())
                                            .forEach(target ->
                                                    events.add(
                                                            SimpleConditionEvent.violated(
                                                                    method,
                                                                    method.getFullName()
                                                                            + " answers a GET but calls "
                                                                            + target)));
                                }
                            });

    /** The api operations that change data and that a method calls, also through its own class. */
    private static List<String> changingCalls(JavaMethod method, java.util.Set<JavaMethod> seen) {
        if (!seen.add(method)) {
            return List.of();
        }
        List<String> found = new java.util.ArrayList<>();
        for (var call : method.getMethodCallsFromSelf()) {
            var owner = call.getTargetOwner();
            // A record's accessor (such as Actions.remove(), "may remove") reads, never changes
            if ((owner.getPackageName() + ".").contains(".api.")
                    && !owner.reflect().isRecord()
                    && changesData(call.getName())) {
                found.add(owner.getSimpleName() + "." + call.getName());
            } else if (owner.equals(method.getOwner())) {
                call.getTarget()
                        .resolveMember()
                        .ifPresent(own -> found.addAll(changingCalls(own, seen)));
            }
        }
        return found;
    }

    /** {@code delete} and {@code deleteFile} change data; {@code address} does not. */
    private static boolean changesData(String name) {
        return CHANGING_OPERATIONS.stream()
                .anyMatch(word ->
                        name.equals(word)
                                || (name.startsWith(word)
                                        && Character.isUpperCase(name.charAt(word.length()))));
    }
}
