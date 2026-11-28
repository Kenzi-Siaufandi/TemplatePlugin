package com.github.kenzisiaufandi.example.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import com.github.kenzisiaufandi.example.ExamplePlugin;
import com.tngtech.archunit.core.domain.AccessTarget.CodeUnitAccessTarget;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMember;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;
import java.util.function.Predicate;

@AnalyzeClasses(packagesOf = ExamplePlugin.class, importOptions = ImportOption.DoNotIncludeTests.class)
class PluginArchitectureTest {
    private static final String BASE_PACKAGE = ExamplePlugin.class.getPackageName();
    private static final Set<String> BLOCKING_IO_TYPES = Set.of(
            "java.io.File",
            "java.io.InputStream",
            "java.io.OutputStream",
            "java.io.Reader",
            "java.io.Writer",
            "java.io.RandomAccessFile",
            "java.net.Socket",
            "java.net.ServerSocket",
            "java.net.DatagramSocket",
            "java.net.URLConnection",
            "java.nio.channels.FileChannel",
            "java.nio.channels.SocketChannel",
            "java.nio.channels.ServerSocketChannel",
            "java.nio.channels.DatagramChannel"
    );
    @ArchTest
    static final ArchRule scheduler_manages_tasks = classes()
        .should(avoidCodeAccesses("avoid unmanaged threads and default async executors", target -> {
            JavaClass owner = target.getOwner();
            return (owner.isAssignableTo(Thread.class)
                    && (target.getName().equals("<init>")
                    || target.getName().equals("sleep")
                    || target.getName().equals("start")))
                    || (owner.getName().equals("java.util.concurrent.CompletableFuture")
                    && Set.of("supplyAsync", "runAsync").contains(target.getName())
                    && target.getRawParameterTypes().size() == 1);
        }))
        .andShould(
                avoidDependencies("avoid timers and executor factories", type -> type.isAssignableTo("java.util.Timer")
                || type.isAssignableTo("java.util.TimerTask")
                || type.getName().equals("java.util.concurrent.Executors"))
        )
        .because("Paper/Bukkit schedulers must own task lifecycle and plugin shutdown");
    @ArchTest
    static final ArchRule modern_time_api = classes()
        .should(
                avoidDependencies("use java.time instead of legacy date types", type -> type.isAssignableTo(
                                "java.util.Date"
                        )
                || type.isAssignableTo("java.util.Calendar"))
        )
        .andShould(
                avoidCodeAccesses("avoid wall-clock millisecond calls", target -> target
                            .getOwner()
                            .isEquivalentTo(System.class)
                && target.getName().equals("currentTimeMillis"))
        )
        .because("java.time makes timestamps and durations explicit; nanoTime remains available for profiling");
    @ArchTest
    static final ArchRule adventure_text_only = classes()
        .should(
                avoidDependencies("avoid legacy chat colors and components", type -> type
                            .getName()
                            .equals("org.bukkit.ChatColor")
                || type.getName().equals("net.md_5.bungee.api.ChatColor")
                || type.getPackageName().startsWith("net.md_5.bungee.api.chat"))
        )
        .because("player-facing text must use Adventure components rather than legacy formatting");
    @ArchTest
    static final ArchRule listener_hygiene = classes()
        .should(new ArchCondition<JavaClass>("keep event handlers in consistently named and packaged listeners") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                boolean listener = type.isAssignableTo("org.bukkit.event.Listener");
                for (var method : type.getMethods()) {
                    if (method.isAnnotatedWith("org.bukkit.event.EventHandler") && !listener) {
                        events.add(SimpleConditionEvent.violated(
                                method,
                                method.getDescription() + " must be declared in a Listener"
                        ));
                    }
                }
                if (listener && (!type.getSimpleName().endsWith("Listener") || !inSubsystem(type, "listeners"))) {
                    events.add(SimpleConditionEvent.violated(
                            type,
                            type.getName() + " must end in Listener and reside in " + BASE_PACKAGE + ".listeners.."
                    ));
                }
            }
        })
        .because("event handlers must be discoverable, registerable Bukkit listeners");
    @ArchTest
    static final ArchRule plugin_logging_only = classes()
        .should(new ArchCondition<JavaClass>("avoid process-wide console streams") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                for (var access : type.getFieldAccessesFromSelf()) {
                    if (access.getTargetOwner().isEquivalentTo(System.class)
                            && Set.of("out", "err").contains(access.getName())) {
                        events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                    }
                }
            }
        })
        .andShould(
                avoidCodeAccesses("use plugin-scoped logging", target -> (target.getName().equals("printStackTrace")
                && target.getOwner().isAssignableTo(Throwable.class))
                || (target.getName().equals("getLogger")
                && target.getOwner().getName().equals("java.util.logging.Logger")))
        )
        .because("Paper's plugin SLF4J or Component logger preserves plugin identity and structured failures");
    @ArchTest
    static final ArchRule no_paper_apis_marked_for_removal = classes()
        .should(new ArchCondition<JavaClass>("avoid Paper/Bukkit APIs deprecated for removal") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                for (var access : type.getAccessesFromSelf()) {
                    access
                        .getTarget()
                        .resolveMember()
                        .ifPresent(member -> {
                            if (isPaperApi(member.getOwner())
                                    && (markedForRemoval(member) || markedForRemoval(member.getOwner()))) {
                                events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                            }
                        });
                }
                for (var dependency : type.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    if (isPaperApi(target) && markedForRemoval(target)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        })
        .because("APIs explicitly marked for removal can disappear on the next Paper upgrade");
    @ArchTest
    static final ArchRule inject_server_dependencies = classes()
        .should(new ArchCondition<JavaClass>("limit static Bukkit access to plugin entry points") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                if (type.isAssignableTo("org.bukkit.plugin.java.JavaPlugin")
                        || type.isAssignableTo("io.papermc.paper.plugin.bootstrap.PluginBootstrap")
                        || type.isAssignableTo("io.papermc.paper.plugin.loader.PluginLoader")) {
                    return;
                }
                for (var access : type.getCodeUnitAccessesFromSelf()) {
                    if (access.getTargetOwner().getName().equals("org.bukkit.Bukkit")) {
                        events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                    }
                }
            }
        })
        .because("services should receive server dependencies through constructors instead of global lookups");
    @ArchTest
    static final ArchRule top_level_packages_are_acyclic = slices()
        .matching(BASE_PACKAGE + ".(*)..")
        .should()
        .beFreeOfCycles()
        .because("top-level subsystems must remain independently understandable and testable");
    @ArchTest
    static final ArchRule storage_owns_blocking_io = classes()
        .should(new ArchCondition<JavaClass>("confine SQL and blocking file/network I/O to storage or persistence") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                if (inSubsystem(type, "storage") || inSubsystem(type, "persistence")) {
                    return;
                }
                for (var dependency : type.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    if (target.getPackageName().equals("java.sql")
                            || target.getPackageName().startsWith("java.sql.")
                            || target.getPackageName().equals("javax.sql")
                            || target.getPackageName().startsWith("javax.sql.")
                            || target.getName().equals("java.nio.file.Files")
                            || BLOCKING_IO_TYPES.stream().anyMatch(target::isAssignableTo)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
                for (var access : type.getCodeUnitAccessesFromSelf()) {
                    CodeUnitAccessTarget target = access.getTarget();
                    if ((target.getOwner().getName().equals("java.net.URL")
                            && Set.of("openConnection", "openStream", "getContent").contains(target.getName()))
                            || (target.getOwner().isAssignableTo("java.net.http.HttpClient")
                            && target.getName().equals("send"))
                            || (target.getOwner().getName().equals("java.net.InetAddress")
                            && Set
                                .of(
                                        "getByName",
                                        "getAllByName",
                                        "getLocalHost",
                                        "isReachable",
                                        "getHostName",
                                        "getCanonicalHostName"
                                )
                                .contains(target.getName()))) {
                        events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                    }
                }
            }
        })
        .because("blocking infrastructure belongs behind a dedicated persistence boundary, not gameplay code");

    private static ArchCondition<JavaClass> avoidCodeAccesses(
            String description,
            Predicate<CodeUnitAccessTarget> forbidden
    ) {
        return new ArchCondition<>(description) {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                for (var access : type.getCodeUnitAccessesFromSelf()) {
                    if (forbidden.test(access.getTarget())) {
                        events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> avoidDependencies(String description, Predicate<JavaClass> forbidden) {
        return new ArchCondition<>(description) {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                for (var dependency : type.getDirectDependenciesFromSelf()) {
                    if (forbidden.test(dependency.getTargetClass())) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean inSubsystem(JavaClass type, String subsystem) {
        String packageName = BASE_PACKAGE + "." + subsystem;
        return type.getPackageName().equals(packageName) || type.getPackageName().startsWith(packageName + ".");
    }

    private static boolean isPaperApi(JavaClass type) {
        return type.getPackageName().startsWith("org.bukkit.") || type.getPackageName().startsWith("io.papermc.");
    }

    private static boolean markedForRemoval(JavaMember member) {
        return member.tryGetAnnotationOfType(Deprecated.class).map(Deprecated::forRemoval).orElse(false);
    }

    private static boolean markedForRemoval(JavaClass type) {
        return type.tryGetAnnotationOfType(Deprecated.class).map(Deprecated::forRemoval).orElse(false);
    }
}
