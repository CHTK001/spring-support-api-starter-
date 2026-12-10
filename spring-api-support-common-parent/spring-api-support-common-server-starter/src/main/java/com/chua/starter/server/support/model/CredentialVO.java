/*
 * Decompiled with CFR 0.152.
 */
package com.chua.starter.server.support.model;

import java.util.List;

public record CredentialVO(String owner, String tokenType, String impersonationLevel, String integrityLevel, Boolean elevated, List<String> groups, List<String> privileges, List<String> capabilities, String seccomp, Boolean noNewPrivs, String securityLabel, List<String> entitlements) {
}

