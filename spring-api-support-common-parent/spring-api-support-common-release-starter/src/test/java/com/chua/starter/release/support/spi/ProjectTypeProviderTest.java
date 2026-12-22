package com.chua.starter.release.support.spi;

import com.chua.common.support.spi.ServiceProvider;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Portal test for {@link ProjectTypeProvider} (the only entry callers use to obtain
 * project-type behaviour). Only the portal contract is asserted: identity, flags,
 * placement planning and the registry fallback. No internal helper is tested.
 */
class ProjectTypeProviderTest {

    private static final String[] ALIASES = {
            "springboot", "fatjar", "git", "separated", "static", "nginx", "model", "docker", "streampark"
    };

    private static ServiceProvider<ProjectTypeProvider> spi() {
        return ServiceProvider.of(ProjectTypeProvider.class);
    }

    @Test
    void registryListsEveryProjectTypeAlias() {
        Set<String> names = spi().getExtensions();
        for (String alias : ALIASES) {
            assertTrue(names.contains(alias.toUpperCase()),
                    "missing project type alias: " + alias + " in " + names);
        }
    }

    @Test
    void everyAliasResolvesToProviderWithMatchingTypeAndLabel() {
        Set<String> types = new HashSet<>();
        for (String alias : ALIASES) {
            ProjectTypeProvider provider = spi().getExtension(alias);
            assertNotNull(provider, "provider not resolvable: " + alias);
            assertEquals(alias, provider.type().toLowerCase(), "type mismatch for " + alias);
            assertNotNull(provider.label());
            assertFalse(provider.label().isBlank(), "blank label for " + alias);
            types.add(provider.type());
        }
        assertEquals(ALIASES.length, types.size(), "project type identifiers must be unique");
    }

    @Test
    void javaProcessAndRuntimeFlagsAreDeclared() {
        ProjectTypeProvider springboot = spi().getExtension("springboot");
        assertTrue(springboot.javaProcess(), "springboot must be a JVM process");
        assertTrue(springboot.runtimeProcess(), "springboot must have a resident process");
        assertFalse(springboot.supportsLibUpgrade());
        assertEquals(ProjectTypeProvider.SOURCE_HOST, springboot.sourceKind());
        assertEquals("app.pid", springboot.pidFile());
        assertTrue(springboot.requiresMainEntry());

        ProjectTypeProvider git = spi().getExtension("git");
        assertTrue(git.javaProcess());
        assertEquals(ProjectTypeProvider.SOURCE_GIT, git.sourceKind());

        ProjectTypeProvider fatjar = spi().getExtension("fatjar");
        assertTrue(fatjar.javaProcess());

        ProjectTypeProvider model = spi().getExtension("model");
        assertFalse(model.javaProcess());
        assertFalse(model.runtimeProcess(), "model repository has no resident process");
        assertFalse(model.requiresMainEntry());

        ProjectTypeProvider staticSite = spi().getExtension("static");
        assertFalse(staticSite.requiresMainEntry());
        assertEquals("logs/nginx.pid", staticSite.pidFile());

        ProjectTypeProvider nginx = spi().getExtension("nginx");
        assertFalse(nginx.requiresMainEntry());

        ProjectTypeProvider separated = spi().getExtension("separated");
        assertTrue(separated.supportsLibUpgrade());
        assertEquals("both", separated.defaultDeployType());

        ProjectTypeProvider streampark = spi().getExtension("streampark");
        assertFalse(streampark.javaProcess());
        assertFalse(streampark.runtimeProcess());
        assertFalse(streampark.requiresMainEntry());
        assertFalse(streampark.supportsLocalOperations());
        assertEquals("streampark", streampark.type());
    }

    @Test
    void archiveInstallProducesExtractPlacement() {
        ProjectTypeProvider springboot = spi().getExtension("springboot");
        ProjectPlacementContext ctx = new ProjectPlacementContext(
                "/opt/app", "app.jar", "", "/tmp/app.jar", true, true, false, "", "");
        List<ProjectPlacement> plan = springboot.placements(ctx);
        assertEquals(1, plan.size());
        assertEquals(ProjectPlacement.Kind.EXTRACT, plan.get(0).kind());
        assertEquals("/opt/app", plan.get(0).targetDir());
    }

    @Test
    void singleFileInstallProducesPlacePlacement() {
        ProjectTypeProvider springboot = spi().getExtension("springboot");
        ProjectPlacementContext ctx = new ProjectPlacementContext(
                "/opt/app", "app.jar", "", "/tmp/app.jar", false, true, false, "", "");
        List<ProjectPlacement> plan = springboot.placements(ctx);
        assertEquals(1, plan.size());
        assertEquals(ProjectPlacement.Kind.PLACE, plan.get(0).kind());
        assertEquals("app.jar", plan.get(0).fileName());
        assertTrue(plan.get(0).restoreOnFailure());
    }

    @Test
    void separatedPlacesMainAndLibByDeployType() {
        ProjectTypeProvider separated = spi().getExtension("separated");
        ProjectPlacementContext defaults = new ProjectPlacementContext(
                "/opt/app", "run.sh", "", "/tmp/app.jar", false, false, false, "", "");
        List<ProjectPlacement> both = separated.placements(defaults);
        assertEquals(2, both.size(), "empty deployType updates both main and lib");
        Set<String> targets = new HashSet<>();
        for (ProjectPlacement placement : both) {
            targets.add(placement.targetDir());
        }
        assertTrue(targets.contains("/opt/app"));
        assertTrue(targets.contains("/opt/app/lib"));

        assertEquals(1, separated.placements(new ProjectPlacementContext(
                "/opt/app", "run.sh", "", "/tmp/app.jar", false, false, false, "", "main")).size());
        assertEquals(1, separated.placements(new ProjectPlacementContext(
                "/opt/app", "run.sh", "", "/tmp/app.jar", false, false, false, "", "lib")).size());
        assertEquals(0, separated.placements(new ProjectPlacementContext(
                "/opt/app", "run.sh", "", "/tmp/app.jar", false, false, false, "", "bogus")).size());
    }

    @Test
    void staticArchiveProducesExtractAndModelHonoursTargetDir() {
        ProjectTypeProvider staticSite = spi().getExtension("static");
        List<ProjectPlacement> staticPlan = staticSite.placements(new ProjectPlacementContext(
                "/var/www", "", "", "/tmp/site.zip", true, true, false, "", ""));
        assertEquals(ProjectPlacement.Kind.EXTRACT, staticPlan.get(0).kind());

        ProjectTypeProvider model = spi().getExtension("model");
        List<ProjectPlacement> modelPlan = model.placements(new ProjectPlacementContext(
                "/data/repo", "", "", "/tmp/model.bin", false, false, false, "models", ""));
        assertEquals(ProjectPlacement.Kind.PLACE, modelPlan.get(0).kind());
        assertEquals("/data/repo/models", modelPlan.get(0).targetDir());
        assertEquals("model.bin", modelPlan.get(0).fileName());
    }

    @Test
    void foregroundCommandAndEscapeArePlatformSafe() {
        ProjectTypeProvider springboot = spi().getExtension("springboot");
        String foreground = springboot.posixForeground("app.jar");
        assertTrue(foreground.contains("java"));
        assertTrue(foreground.contains("app.jar"));

        ProjectTypeProvider staticSite = spi().getExtension("static");
        assertEquals("nginx -g 'daemon off;'", staticSite.posixForeground(""));

        assertEquals("a'\\''b", ProjectTypeProvider.escape("a'b"));
        assertEquals("", ProjectTypeProvider.escape(null));
    }

    @Test
    void registryResolvesKnownTypeAndFallsBackToGeneric() {
        ProjectTypeProviderRegistry registry = new ProjectTypeProviderRegistry();
        assertEquals("springboot", registry.resolveOrGeneric("SPRINGBOOT").type());
        assertTrue(registry.supports("nginx"));
        assertFalse(registry.supports("plan9"));
        ProjectTypeProvider fallback = registry.resolveOrGeneric("plan9");
        assertEquals("generic", fallback.type(), "unknown type must fall back to generic");
        assertTrue(registry.supportedTypes().contains("springboot"));
        assertEquals(ALIASES.length, registry.providers().size(),
                "registry must expose every project type once");
    }
}
