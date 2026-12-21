/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.spi.annotations.Spi
 */
package com.chua.starter.release.support.provider.project.type;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.release.support.spi.ProjectPlacement;
import com.chua.starter.release.support.spi.ProjectPlacementContext;
import com.chua.starter.release.support.spi.ProjectTypeProvider;
import com.chua.starter.release.support.util.ProjectScripts;
import java.util.List;

@Spi(value={"docker"}, order=100)
public class DockerProjectTypeProvider
implements ProjectTypeProvider {
    @Override
    public String type() {
        return "docker";
    }

    @Override
    public String label() {
        return "Docker";
    }

    @Override
    public ProjectScripts.Scripts scripts(boolean windows, String mainEntry) {
        return windows ? ProjectScripts.windowsDocker(mainEntry) : ProjectScripts.linuxDocker(mainEntry);
    }

    @Override
    public List<ProjectPlacement> placements(ProjectPlacementContext context) {
        if (context.autoExtract() && context.archive()) {
            return List.of(ProjectPlacement.extract("解压构建上下文到项目目录", context.projectPath()));
        }
        return List.of(ProjectPlacement.place("投放构建产物到项目目录", context.projectPath(), context.packageName(), false, false));
    }

    @Override
    public String pidFile() {
        return "app.pid";
    }

    @Override
    public String posixForeground(String mainEntry) {
        String name = mainEntry == null ? "" : mainEntry.trim();
        return name.isEmpty() ? "" : "docker start -a '" + ProjectTypeProvider.escape(name) + "'";
    }
}

