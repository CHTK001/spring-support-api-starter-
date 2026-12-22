package com.chua.starter.release.support.provider.project.type;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.release.support.spi.ProjectPlacement;
import com.chua.starter.release.support.spi.ProjectPlacementContext;
import com.chua.starter.release.support.spi.ProjectTypeProvider;
import com.chua.starter.release.support.util.ProjectScripts;

import java.util.List;

/** StreamPark 计算应用项目：项目台账只做关联与只读展示，应用生命周期由 StreamPark Console 管理。 */
@Spi(value = "streampark", order = 90)
public class StreamParkProjectTypeProvider implements ProjectTypeProvider {

    @Override
    public String type() {
        return "streampark";
    }

    @Override
    public String label() {
        return "StreamPark 计算应用";
    }

    @Override
    public ProjectScripts.Scripts scripts(boolean windows, String mainEntry) {
        return new ProjectScripts.Scripts("", "", "", "");
    }

    @Override
    public List<ProjectPlacement> placements(ProjectPlacementContext context) {
        return List.of();
    }

    @Override
    public boolean requiresMainEntry() {
        return false;
    }

    @Override
    public boolean runtimeProcess() {
        return false;
    }

    @Override
    public boolean supportsLocalOperations() {
        return false;
    }

    @Override
    public boolean javaProcess() {
        return false;
    }
}
