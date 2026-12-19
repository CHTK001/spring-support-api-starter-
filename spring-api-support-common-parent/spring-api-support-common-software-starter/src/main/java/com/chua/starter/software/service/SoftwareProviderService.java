package com.chua.starter.software.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.starter.common.support.software.SoftwareProviderConfig;
import com.chua.starter.software.entity.SwProvider;
import com.chua.starter.software.event.SoftwareEventService;
import com.chua.starter.software.mapper.SwProviderMapper;
import com.chua.starter.software.support.GlobMatcher;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SoftwareProviderService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareProviderService.class);
    private static final String BUILTIN_RESOURCE = "software/builtin-providers.json";
    private final SwProviderMapper providerMapper;
    private final SoftwareEventService eventService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SoftwareProviderService(SwProviderMapper providerMapper, SoftwareEventService eventService) {
        this.providerMapper = providerMapper;
        this.eventService = eventService;
    }

    @Transactional(rollbackFor={Exception.class})
    public int importBuiltinIfAbsent() {
        List<SwProvider> builtin = this.loadBuiltin();
        int inserted = 0;
        for (SwProvider provider : builtin) {
            SwProvider exist = (SwProvider)this.providerMapper.selectOne((Wrappers.<SwProvider>lambdaQuery().eq(SwProvider::getName, (Object)provider.getName())).last("limit 1"));
            if (exist != null) {
                continue;
            }
            this.providerMapper.insert(provider);
            ++inserted;
        }
        if (inserted > 0) {
            log.info("[software-provider] \u5bfc\u5165\u5185\u7f6e\u6a21\u677f {} \u6761", (Object)inserted);
        }
        return inserted;
    }

    public Page<SwProvider> page(int pageNum, int pageSize, String keyword, String category, Integer enabled) {
        return (Page)this.providerMapper.selectPage((IPage)new Page((long)pageNum, (long)pageSize), ((((Wrappers.<SwProvider>lambdaQuery().and(keyword != null && !keyword.isBlank(), wrapper -> ((((wrapper.like(SwProvider::getName, (Object)keyword)).or()).like(SwProvider::getNote, (Object)keyword)).or()).like(SwProvider::getAliases, (Object)keyword))).eq(category != null && !category.isBlank(), SwProvider::getCategory, (Object)category)).eq(enabled != null, SwProvider::getEnabled, (Object)enabled)).orderByAsc(SwProvider::getSort)).orderByAsc(SwProvider::getId));
    }

    public List<SwProvider> listEnabled() {
        return this.providerMapper.selectList(((Wrappers.<SwProvider>lambdaQuery().eq(SwProvider::getEnabled, (Object)1)).orderByAsc(SwProvider::getSort)).orderByAsc(SwProvider::getId));
    }

    public SwProvider get(Long id) {
        return (SwProvider)this.providerMapper.selectById(id);
    }

    public SwProvider match(String softwareName) {
        if (softwareName == null || softwareName.isBlank()) {
            return null;
        }
        String normalized = softwareName.trim().toLowerCase();
        for (SwProvider provider : this.listEnabled()) {
            String name;
            String string = name = provider.getName() == null ? "" : provider.getName().trim().toLowerCase();
            if (name.equals(normalized)) {
                return provider;
            }
            for (String alias : this.readArray(provider.getAliases())) {
                if (!alias.trim().toLowerCase().equals(normalized)) {
                    continue;
                }
                return provider;
            }
            for (String pattern : this.readArray(provider.getNamePatterns())) {
                if (!GlobMatcher.matches(pattern, softwareName)) {
                    continue;
                }
                return provider;
            }
        }
        return null;
    }

    @Transactional(rollbackFor={Exception.class})
    public SwProvider create(SwProvider form) {
        this.requireNotDuplicated(form.getName(), null);
        form.setId(null);
        form.setBuiltin(Boolean.FALSE);
        form.setEnabled(form.getEnabled() == null ? 1 : form.getEnabled());
        form.setSort(form.getSort() == null ? 0 : form.getSort());
        form.setPlatform(SoftwareProviderService.defaultIfBlank(form.getPlatform(), "windows"));
        form.setArchitecture(SoftwareProviderService.defaultIfBlank(form.getArchitecture(), "any"));
        form.setCategory(SoftwareProviderService.defaultIfBlank(form.getCategory(), "software"));
        form.setProviderType(SoftwareProviderService.normalizeProviderType(form.getProviderType()));
        form.setVendor(SoftwareProviderService.defaultIfBlank(form.getVendor(), "official"));
        form.setRegion(SoftwareProviderService.defaultIfBlank(form.getRegion(), "intl"));
        form.setAliases(this.normalizeArray(form.getAliases()));
        form.setNamePatterns(this.normalizeArray(form.getNamePatterns()));
        form.setFilePatterns(this.normalizeArray(form.getFilePatterns()));
        this.providerMapper.insert(form);
        this.eventService.publishProvider(form);
        return form;
    }

    @Transactional(rollbackFor={Exception.class})
    public SwProvider update(Long id, SwProvider form) {
        SwProvider exist = this.require(id);
        if (form.getName() != null && !form.getName().isBlank()) {
            this.requireNotDuplicated(form.getName().trim(), id);
            exist.setName(form.getName().trim());
        }
        exist.setAliases(this.normalizeArray(SoftwareProviderService.coalesce(form.getAliases(), exist.getAliases())));
        exist.setNamePatterns(this.normalizeArray(SoftwareProviderService.coalesce(form.getNamePatterns(), exist.getNamePatterns())));
        exist.setFilePatterns(this.normalizeArray(SoftwareProviderService.coalesce(form.getFilePatterns(), exist.getFilePatterns())));
        exist.setOfficialSite(SoftwareProviderService.coalesce(form.getOfficialSite(), exist.getOfficialSite()));
        exist.setReleasePage(SoftwareProviderService.coalesce(form.getReleasePage(), exist.getReleasePage()));
        exist.setGithubRepo(SoftwareProviderService.coalesce(form.getGithubRepo(), exist.getGithubRepo()));
        exist.setDownloadUrl(SoftwareProviderService.coalesce(form.getDownloadUrl(), exist.getDownloadUrl()));
        exist.setVersionIndex(SoftwareProviderService.coalesce(form.getVersionIndex(), exist.getVersionIndex()));
        exist.setFormat(SoftwareProviderService.coalesce(form.getFormat(), exist.getFormat()));
        exist.setPlatform(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.coalesce(form.getPlatform(), exist.getPlatform()), "windows"));
        exist.setArchitecture(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.coalesce(form.getArchitecture(), exist.getArchitecture()), "any"));
        exist.setVendor(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.coalesce(form.getVendor(), exist.getVendor()), "official"));
        exist.setRegion(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.coalesce(form.getRegion(), exist.getRegion()), "intl"));
        exist.setCategory(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.coalesce(form.getCategory(), exist.getCategory()), "software"));
        exist.setProviderType(SoftwareProviderService.normalizeProviderType(SoftwareProviderService.coalesce(form.getProviderType(), exist.getProviderType())));
        exist.setLogoUrl(SoftwareProviderService.coalesce(form.getLogoUrl(), exist.getLogoUrl()));
        exist.setNote(SoftwareProviderService.coalesce(form.getNote(), exist.getNote()));
        if (form.getEnabled() != null) {
            exist.setEnabled(form.getEnabled());
        }
        if (form.getSort() != null) {
            exist.setSort(form.getSort());
        }
        this.providerMapper.updateById(exist);
        this.eventService.publishProvider(exist);
        return exist;
    }

    @Transactional(rollbackFor={Exception.class})
    public boolean delete(Long id) {
        SwProvider exist = this.require(id);
        this.providerMapper.deleteById(exist.getId());
        this.eventService.publishProvider(Map.of("deleted", exist.getId()));
        return true;
    }

    public void saveLogo(Long id, String logoUrl) {
        if (logoUrl == null || logoUrl.isBlank()) {
            return;
        }
        SwProvider exist = (SwProvider)this.providerMapper.selectById(id);
        if (exist == null || logoUrl.equals(exist.getLogoUrl())) {
            return;
        }
        exist.setLogoUrl(logoUrl);
        this.providerMapper.updateById(exist);
    }

    public SoftwareProviderConfig toConfig(SwProvider provider) {
        if (provider == null) {
            return null;
        }
        return new SoftwareProviderConfig(provider.getName(), this.readArray(provider.getAliases()), this.readArray(provider.getNamePatterns()), this.readArray(provider.getFilePatterns()), provider.getOfficialSite(), provider.getReleasePage(), provider.getGithubRepo(), provider.getDownloadUrl(), provider.getVersionIndex(), provider.getFormat(), provider.getPlatform(), provider.getArchitecture(), provider.getVendor(), provider.getRegion(), provider.getCategory(), provider.getLogoUrl(), provider.getNote());
    }

    public Map<String, Long> countByCategory() {
        LinkedHashMap<String, Long> out = new LinkedHashMap<String, Long>();
        for (SwProvider provider : this.providerMapper.selectList(null)) {
            String category = SoftwareProviderService.defaultIfBlank(provider.getCategory(), "software");
            out.merge(category, 1L, Long::sum);
        }
        return out;
    }

    private List<SwProvider> loadBuiltin() {
        ClassPathResource resource = new ClassPathResource(BUILTIN_RESOURCE);
        if (!resource.exists()) {
            log.warn("[software-provider] \u5185\u7f6e\u6a21\u677f\u8d44\u6e90\u4e0d\u5b58\u5728: {}", (Object)BUILTIN_RESOURCE);
            return List.of();
        }
        try (InputStream inputStream = resource.getInputStream()) {
            List<Map<String, Object>> rows = this.objectMapper.readValue(inputStream, new TypeReference<List<Map<String, Object>>>() {});
            ArrayList<SwProvider> out = new ArrayList<SwProvider>(rows.size());
            int sort = 0;
            for (Map<String, Object> row : rows) {
                SwProvider provider = new SwProvider();
                provider.setName(SoftwareProviderService.text(row.get("name")));
                if (provider.getName() == null || provider.getName().isBlank()) {
                    continue;
                }
                provider.setAliases(this.writeArray(row.get("aliases")));
                provider.setNamePatterns(this.writeArray(row.get("namePatterns")));
                provider.setFilePatterns(this.writeArray(row.get("filePatterns")));
                provider.setOfficialSite(SoftwareProviderService.text(row.get("officialSite")));
                provider.setReleasePage(SoftwareProviderService.text(row.get("releasePage")));
                provider.setGithubRepo(SoftwareProviderService.text(row.get("githubRepo")));
                provider.setDownloadUrl(SoftwareProviderService.text(row.get("downloadUrl")));
                provider.setVersionIndex(SoftwareProviderService.text(row.get("versionIndex")));
                provider.setFormat(SoftwareProviderService.text(row.get("format")));
                provider.setPlatform(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.text(row.get("platform")), "windows"));
                provider.setArchitecture(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.text(row.get("architecture")), "any"));
                provider.setVendor(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.text(row.get("vendor")), "official"));
                provider.setRegion(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.text(row.get("region")), "intl"));
                provider.setCategory(SoftwareProviderService.defaultIfBlank(SoftwareProviderService.text(row.get("category")), "software"));
                provider.setProviderType(SoftwareProviderService.normalizeProviderType(SoftwareProviderService.text(row.get("providerType"))));
                provider.setNote(SoftwareProviderService.text(row.get("note")));
                provider.setBuiltin(Boolean.TRUE);
                provider.setEnabled(1);
                provider.setSort(sort++);
                out.add(provider);
            }
            return out;
        } catch (IOException e) {
            log.warn("[software-provider] \u8bfb\u53d6\u5185\u7f6e\u6a21\u677f\u5931\u8d25: {}", (Object)e.getMessage());
            return List.of();
        }
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String writeArray(Object value) {
        List list;
        if (!(value instanceof List) || (list = (List)value).isEmpty()) {
            return null;
        }
        try {
            return this.objectMapper.writeValueAsString(list.stream().map(String::valueOf).toList());
        }
        catch (IOException e) {
            return null;
        }
    }

    private List<String> readArray(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        String value = json.trim();
        if (!value.startsWith("[")) {
            ArrayList<String> out = new ArrayList<String>();
            for (String item : value.split("[,;]")) {
                if (item.isBlank()) {
                    continue;
                }
                out.add(item.trim());
            }
            return out;
        }
        try {
            return this.objectMapper.readValue(value, new TypeReference<List<String>>() {});
        }
        catch (IOException e) {
            return List.of();
        }
    }

    private String normalizeArray(String json) {
        List<String> items = this.readArray(json);
        if (items.isEmpty()) {
            return null;
        }
        try {
            return this.objectMapper.writeValueAsString(items);
        }
        catch (IOException e) {
            return null;
        }
    }

    private static String coalesce(String incoming, String exist) {
        return incoming == null || incoming.isBlank() ? exist : incoming.trim();
    }

    private static String defaultIfBlank(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    /** 提供商类型归一：只认 software（单软件）/ suite（软件集），其它值按 software 处理。 */
    private static String normalizeProviderType(String value) {
        if (value == null || value.isBlank()) {
            return "software";
        }
        String normalized = value.trim().toLowerCase();
        if ("suite".equals(normalized) || "collection".equals(normalized) || "\u8f6f\u4ef6\u96c6".equals(normalized)) {
            return "suite";
        }
        return "software";
    }

    private void requireNotDuplicated(String name, Long excludeId) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("\u8f6f\u4ef6\u540d\u4e0d\u80fd\u4e3a\u7a7a");
        }
        SwProvider exist = (SwProvider)this.providerMapper.selectOne((Wrappers.<SwProvider>lambdaQuery().eq(SwProvider::getName, (Object)name.trim())).last("limit 1"));
        if (exist != null && !exist.getId().equals(excludeId)) {
            throw new IllegalArgumentException("\u63d0\u4f9b\u5546\u5df2\u5b58\u5728: " + name);
        }
    }

    private SwProvider require(Long id) {
        SwProvider provider = (SwProvider)this.providerMapper.selectById(id);
        if (provider == null) {
            throw new IllegalArgumentException("\u63d0\u4f9b\u5546\u4e0d\u5b58\u5728: " + id);
        }
        return provider;
    }
}

