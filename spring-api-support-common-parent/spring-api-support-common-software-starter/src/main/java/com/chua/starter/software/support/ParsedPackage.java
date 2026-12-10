package com.chua.starter.software.support;

public record ParsedPackage(String name, String version, String platform, String architecture, String remainder) {
    public boolean hasVersion() {
        return this.version != null && !this.version.isBlank();
    }

    public String mergeKey() {
        return (this.name == null ? "" : this.name.trim().toLowerCase()) + "|" + this.platform + "|" + this.architecture;
    }
}

