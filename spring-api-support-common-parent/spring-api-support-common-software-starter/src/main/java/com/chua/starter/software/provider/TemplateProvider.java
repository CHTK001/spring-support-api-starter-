package com.chua.starter.software.provider;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.common.support.software.SoftwareHttp;
import com.chua.starter.common.support.software.SoftwareProvider;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.common.support.software.SoftwareVersionInfo;
import com.chua.starter.software.support.AssetSelector;
import java.util.List;
import java.util.Optional;

@Spi(value={"template"})
public class TemplateProvider
implements SoftwareProvider {
    public String name() {
        return "template";
    }

    public boolean supports(SoftwareProviderConfig config) {
        return config != null && config.downloadUrl() != null && !config.downloadUrl().isBlank();
    }

    public List<SoftwareVersionInfo> listVersions(SoftwareProviderConfig config, SoftwareHttp http) {
        return List.of();
    }

    public Optional<String> resolveDownloadUrl(SoftwareProviderConfig config, String version, SoftwareHttp http) {
        if (config == null || version == null || version.isBlank()) {
            return Optional.empty();
        }
        String template = config.downloadUrl();
        if (template == null || template.isBlank()) {
            return Optional.empty();
        }
        String url = template.contains("{version}") ? template.replace("{version}", version.trim()) : template;
        boolean accepted = AssetSelector.accepts(url, config.formats(), config.platformOrDefault(), config.architectureOrDefault());
        return accepted ? Optional.of(url) : Optional.empty();
    }
}

