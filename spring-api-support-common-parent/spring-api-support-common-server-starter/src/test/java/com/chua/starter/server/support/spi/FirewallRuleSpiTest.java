package com.chua.starter.server.support.spi;

import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.enums.ShellDialect;
import com.chua.starter.server.support.model.FirewallRuleUpdateVO;
import com.chua.starter.server.support.model.HostActionVO;
import com.chua.starter.server.support.spi.impl.MacHostOperations;
import com.chua.starter.server.support.spi.impl.PosixHostOperations;
import com.chua.starter.server.support.spi.impl.WindowsHostOperations;
import com.chua.starter.server.support.support.ShellSupport;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 防火墙规则修改（{@link HostOperations#updateFirewallRule}）的跨平台 SPI 语义测试。
 *
 * <p>用假通道捕获 {@code HostOperations} 实际拼出的命令并回放输出，不依赖真实主机：
 * Windows 验证 {@code netsh advfirewall firewall set rule ... new ...} 只写要改的属性；
 * Linux 验证同链 {@code iptables -R}、跨链「先插后删」以及删除失败时的回滚；
 * macOS 验证锚点行原地替换（awk）+ {@code pfctl -f} 重载与序号越界保护。</p>
 */
class FirewallRuleSpiTest {

    /**
     * 假通道：记录每条下发命令，按 responder 返回输出。
     */
    private static final class FakeChannel implements InvocationHandler {
        private final List<String> commands = new ArrayList<>();
        private final Function<String, String> responder;

        FakeChannel(Function<String, String> responder) {
            this.responder = responder;
        }

        SystemInfoProvider provider() {
            return (SystemInfoProvider) Proxy.newProxyInstance(
                    SystemInfoProvider.class.getClassLoader(),
                    new Class<?>[]{SystemInfoProvider.class}, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "exec":
                    String cmd = String.valueOf(args[1]);
                    commands.add(cmd);
                    return responder.apply(cmd);
                case "shellDialect":
                    return ShellDialect.CMD;
                case "toString":
                    return "FakeChannel";
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                default:
                    return null;
            }
        }
    }

    private static MsServerHost host(String platform) {
        MsServerHost host = new MsServerHost();
        host.setServerHostName("test-" + platform.toLowerCase());
        host.setServerHostOsType(platform);
        return host;
    }

    private static final String FAIL_NOW = ShellSupport.FAIL_MARK + ":退出码 1";

    /* ---------------- Windows（netsh advfirewall firewall set rule） ---------------- */

    @Test
    void windowsUpdateBuildsSetRuleCommandWithAllChangedFields() {
        FakeChannel ch = new FakeChannel(cmd -> cmd.contains("show rule") ? "Rule \"NewName\" 已存在" : "Ok.");
        WindowsHostOperations ops = new WindowsHostOperations(ch.provider(), host("WINDOWS"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "OldName", null, null, "NewName", "out", "block", "tcp", "8080,8443", "C:\\app\\a.exe", "false"));
        assertTrue(r.success(), r.message());
        String update = ch.commands.get(0);
        assertTrue(update.contains("netsh advfirewall firewall set rule name=\"OldName\" new name=\"NewName\""
                + " dir=OUT action=BLOCK protocol=TCP localport=8080,8443 program=\"C:\\app\\a.exe\" enable=no"), update);
        assertTrue(ch.commands.get(1).contains("netsh advfirewall firewall show rule name=\"NewName\""), ch.commands.get(1));
        assertTrue(r.message().contains("已重命名为 NewName"), r.message());
    }

    @Test
    void windowsUpdateLeavesProtocolPortUntouchedWhenProtocolBlank() {
        FakeChannel ch = new FakeChannel(cmd -> cmd.contains("show rule") ? "RuleName" : "");
        WindowsHostOperations ops = new WindowsHostOperations(ch.provider(), host("WINDOWS"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "RuleName", null, null, "", "in", "allow", "", "9999", "", "true"));
        assertTrue(r.success(), r.message());
        String update = ch.commands.get(0);
        assertTrue(update.contains("set rule name=\"RuleName\" new dir=IN action=ALLOW enable=yes"), update);
        assertFalse(update.contains("protocol="), update);
        assertFalse(update.contains("localport="), update);
        assertFalse(update.contains(" name=\"\""), update);
        assertFalse(update.contains("program="), update);
        assertTrue(r.message().contains("已更新"), r.message());
    }

    @Test
    void windowsUpdateRejectsMissingNameAndNoChange() {
        FakeChannel ch = new FakeChannel(cmd -> "RuleName");
        WindowsHostOperations ops = new WindowsHostOperations(ch.provider(), host("WINDOWS"));
        HostActionVO noName = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                " ", null, null, "New", "in", "allow", "", "", "", ""));
        assertFalse(noName.success());
        assertTrue(noName.message().contains("缺少原规则名"), noName.message());
        HostActionVO noChange = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "RuleName", null, null, "", "", "", "", "", "", ""));
        assertFalse(noChange.success());
        assertTrue(noChange.message().contains("没有需要修改的字段"), noChange.message());
        assertTrue(ch.commands.isEmpty(), "无可改字段时不应下发命令");
    }

    @Test
    void windowsUpdateFailsWhenTargetRuleNotVisibleAfterwards() {
        FakeChannel ch = new FakeChannel(cmd -> cmd.contains("show rule") ? "" : "");
        WindowsHostOperations ops = new WindowsHostOperations(ch.provider(), host("WINDOWS"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "OldName", null, null, "NewName", "in", "allow", "", "", "", ""));
        assertFalse(r.success());
        assertTrue(r.message().contains("修改后未查询到 NewName"), r.message());
    }

    /* ---------------- Linux（iptables -R / 跨链 -I + -D） ---------------- */

    @Test
    void linuxUpdateSameChainReplacesRuleInPlace() {
        FakeChannel ch = new FakeChannel(cmd -> "");
        PosixHostOperations ops = new PosixHostOperations(ch.provider(), host("LINUX"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "", "input", 3, null, "in", "block", "tcp", "8080", null, null));
        assertTrue(r.success(), r.message());
        assertEquals(1, ch.commands.size(), ch.commands.toString());
        assertTrue(ch.commands.get(0).contains("iptables -R INPUT 3 -p tcp --dport 8080 -j DROP"), ch.commands.get(0));
        assertTrue(r.message().contains("INPUT #3 已更新"), r.message());
    }

    @Test
    void linuxUpdateCrossChainInsertsNewThenDeletesOld() {
        FakeChannel ch = new FakeChannel(cmd -> "");
        PosixHostOperations ops = new PosixHostOperations(ch.provider(), host("LINUX"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "", "INPUT", 2, null, "out", "allow", "udp", "53", null, null));
        assertTrue(r.success(), r.message());
        assertEquals(2, ch.commands.size(), ch.commands.toString());
        assertTrue(ch.commands.get(0).contains("iptables -I OUTPUT 1 -p udp --dport 53 -j ACCEPT"), ch.commands.get(0));
        assertTrue(ch.commands.get(1).contains("iptables -D INPUT 2"), ch.commands.get(1));
        assertTrue(r.message().contains("移动到 OUTPUT #1"), r.message());
    }

    @Test
    void linuxUpdateCrossChainRollsBackWhenDeleteFails() {
        FakeChannel ch = new FakeChannel(cmd -> cmd.contains("iptables -D INPUT 2") ? FAIL_NOW : "");
        PosixHostOperations ops = new PosixHostOperations(ch.provider(), host("LINUX"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "", "INPUT", 2, null, "out", "allow", "tcp", "443", null, null));
        assertFalse(r.success());
        assertTrue(r.message().contains("已回滚"), r.message());
        assertEquals(3, ch.commands.size(), ch.commands.toString());
        assertTrue(ch.commands.get(2).contains("iptables -D OUTPUT 1"), ch.commands.get(2));
    }

    @Test
    void linuxUpdateRejectsIllegalChainAndMissingDirectionOrAction() {
        FakeChannel ch = new FakeChannel(cmd -> "");
        PosixHostOperations ops = new PosixHostOperations(ch.provider(), host("LINUX"));
        assertFalse(ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "", "INPUT; rm -rf /", 1, null, "in", "allow", "", "", null, null)).success());
        assertTrue(ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "", "INPUT", 0, null, "in", "allow", "", "", null, null)).message().contains("chain/num"));
        assertTrue(ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "", "INPUT", 1, null, "", "allow", "", "", null, null)).message().contains("缺少方向"));
        assertTrue(ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "", "INPUT", 1, null, "in", "deny", "", "", null, null)).message().contains("缺少动作"));
        assertTrue(ch.commands.isEmpty(), "非法入参不应下发任何命令");
    }

    /* ---------------- macOS（pf 锚点行原地替换 + 重载） ---------------- */

    @Test
    void macUpdateRewritesAnchorLineAndReloads() {
        FakeChannel ch = new FakeChannel(cmd -> "");
        MacHostOperations ops = new MacHostOperations(ch.provider(), host("MACOS"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "#1", "ms-monitor", 1, null, "in", "block", "tcp", "2323", null, null));
        assertTrue(r.success(), r.message());
        String script = ch.commands.get(0);
        assertTrue(script.contains("awk -v n=1 -v r='block in proto tcp from any to any port = 2323' 'NR==n{print r; next}{print}' $F > $F.tmp && mv $F.tmp $F"), script);
        assertTrue(script.contains("[ \"$L\" -ge 1 ]"), script);
        assertTrue(script.contains("pfctl -f /etc/pf.conf && pfctl -E"), script);
        assertTrue(r.message().contains("第 1 条规则已更新"), r.message());
    }

    @Test
    void macUpdateFormatsCommaPortAsPfSet() {
        FakeChannel ch = new FakeChannel(cmd -> "");
        MacHostOperations ops = new MacHostOperations(ch.provider(), host("MACOS"));
        HostActionVO r = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "#2", "ms-monitor", 2, null, "out", "allow", "tcp", "80,443", null, null));
        assertTrue(r.success(), r.message());
        assertTrue(ch.commands.get(0).contains("-v r='pass out proto tcp from any to any port { 80, 443 }'"), ch.commands.get(0));
    }

    @Test
    void macUpdateRejectsMissingNumAndReportsFailureFromProbe() {
        FakeChannel ch = new FakeChannel(cmd -> FAIL_NOW);
        MacHostOperations ops = new MacHostOperations(ch.provider(), host("MACOS"));
        assertTrue(ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "#1", "ms-monitor", 0, null, "in", "allow", "", "", null, null)).message().contains("缺少规则序号"));
        assertTrue(ch.commands.isEmpty());
        HostActionVO failed = ops.updateFirewallRule(new FirewallRuleUpdateVO(
                "#1", "ms-monitor", 1, null, "in", "allow", "", "", null, null));
        assertFalse(failed.success());
        assertTrue(failed.message().contains("pf 规则修改失败"), failed.message());
    }
}
