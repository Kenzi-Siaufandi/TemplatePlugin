package com.github.kenzisiaufandi.example;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;

public final class ExamplePluginLoader implements PluginLoader {
    @Override
    public void classloader(PluginClasspathBuilder classpathBuilder) {
        MavenLibraryResolver libraries = new MavenLibraryResolver();

        libraries.addDependency(new Dependency(new DefaultArtifact("io.github.revxrsal:lamp.common:4.0.1"), null));
        libraries.addDependency(new Dependency(new DefaultArtifact("io.github.revxrsal:lamp.bukkit:4.0.1"), null));
        libraries.addDependency(new Dependency(new DefaultArtifact("com.mysql:mysql-connector-j:26.10.0"), null));
        libraries.addDependency(new Dependency(new DefaultArtifact("org.xerial:sqlite-jdbc:3.54.1.0"), null));
        libraries.addDependency(new Dependency(new DefaultArtifact("redis.clients:jedis:8.1.0"), null));
        libraries.addDependency(new Dependency(new DefaultArtifact("com.zaxxer:HikariCP:7.1.0"), null));

        libraries.addRepository(new RemoteRepository.Builder(
                "central",
                "default",
                MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR
        )
            .build()
        );

        classpathBuilder.addLibrary(libraries);
    }
}
