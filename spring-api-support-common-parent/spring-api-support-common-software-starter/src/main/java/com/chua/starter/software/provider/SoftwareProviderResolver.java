package com.chua.starter.software.provider;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.common.support.software.SoftwareHttp;
import com.chua.starter.common.support.software.SoftwareLogo;
import com.chua.starter.common.support.software.SoftwareProvider;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.common.support.software.SoftwareVersionInfo;
import com.chua.starter.software.support.VersionComparator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SoftwareProviderResolver {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareProviderResolver.class);
    private static final Map<String, Integer> PRIORITY = Map.of("github", 0, "version-index", 1, "official-site", 2, "template", 3);

    public List<SoftwareVersionInfo> listVersions(SoftwareProviderConfig config, SoftwareHttp http) {
        if (config == null) {
            return List.of();
        }
        if (!config.hasVersionSource()) {
            return List.of();
        }
        LinkedHashMap<String, SoftwareVersionInfo> merged = new LinkedHashMap<String, SoftwareVersionInfo>();
        for (SoftwareProvider provider : this.orderedProviders()) {
            if (!this.safeSupports(provider, config)) {
                continue;
            }
            try {
                for (SoftwareVersionInfo info : provider.listVersions(config, http)) {
                    if (info == null || info.version() == null || info.version().isBlank() || info.downloadUrl() == null || info.downloadUrl().isBlank()) {
                        continue;
                    }
                    merged.putIfAbsent(info.version().trim(), info);
                }
            }
            catch (Exception e) {
                log.debug("[software] \u63d0\u4f9b\u5546 {} \u679a\u4e3e\u7248\u672c\u5931\u8d25: software={}, error={}", new Object[]{provider.name(), config.name(), e.getMessage()});
            }
        }
        ArrayList<SoftwareVersionInfo> out = new ArrayList<SoftwareVersionInfo>(merged.values());
        out.sort(Comparator.comparing(SoftwareVersionInfo::version, (left, right) -> VersionComparator.INSTANCE.compare((String)right, (String)left)));
        return out;
    }

    public Optional<String> resolveDownloadUrl(SoftwareProviderConfig config, String version, SoftwareHttp http) {
        if (config == null || version == null || version.isBlank()) {
            return Optional.empty();
        }
        for (SoftwareProvider provider : this.orderedProviders()) {
            if (!this.safeSupports(provider, config)) {
                continue;
            }
            try {
                Optional url = provider.resolveDownloadUrl(config, version, http);
                if (!url.isPresent()) {
                    continue;
                }
                return url;
            }
            catch (Exception e) {
                log.debug("[software] \u63d0\u4f9b\u5546 {} \u89e3\u6790\u76f4\u94fe\u5931\u8d25: version={}, error={}", new Object[]{provider.name(), version, e.getMessage()});
            }
        }
        return Optional.empty();
    }

    public Optional<SoftwareLogo> resolveLogo(SoftwareProviderConfig config, SoftwareHttp http) {
        if (config == null) {
            return Optional.empty();
        }
        for (SoftwareProvider provider : this.orderedProviders()) {
            if (!this.safeSupports(provider, config)) {
                continue;
            }
            try {
                Optional logo = provider.resolveLogo(config, http);
                if (!logo.isPresent()) {
                    continue;
                }
                return logo;
            }
            catch (Exception e) {
                log.debug("[software] \u63d0\u4f9b\u5546 {} \u89e3\u6790\u56fe\u6807\u5931\u8d25: software={}, error={}", new Object[]{provider.name(), config.name(), e.getMessage()});
            }
        }
        return Optional.empty();
    }

    public List<String> providerNames() {
        ArrayList<String> names = new ArrayList<String>();
        for (SoftwareProvider provider : this.orderedProviders()) {
            names.add(provider.name());
        }
        return names;
    }

    private List<SoftwareProvider> orderedProviders() {
        ArrayList<SoftwareProvider> providers = new ArrayList<SoftwareProvider>(ServiceProvider.of(SoftwareProvider.class).collect());
        providers.sort(Comparator.comparingInt(provider -> PRIORITY.getOrDefault(provider.name(), 99)));
        return providers;
    }

    private boolean safeSupports(SoftwareProvider provider, SoftwareProviderConfig config) {
        try {
            return provider.supports(config);
        }
        catch (Exception e) {
            return false;
        }
    }
}

