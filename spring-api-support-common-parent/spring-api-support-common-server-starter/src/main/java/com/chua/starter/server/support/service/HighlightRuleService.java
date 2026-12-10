package com.chua.starter.server.support.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.starter.server.support.entity.MsServerHighlightRule;
import com.chua.starter.server.support.mapper.MsServerHighlightRuleMapper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 进程高亮规则服务。
 *
 * <p>规则分两级：{@code hostId = 0} 是全局规则，其余按主机归属。查询时把「本主机的规则」
 * 与「全局规则」合并返回，本机规则排在前面（同优先级时主机规则先命中），排序统一按
 * {@code priority} 降序，由前端叠样式时逐条判定。</p>
 *
 * @author CH
 * @since 4.0.0.58
 */
@Service
public class HighlightRuleService {

    private final MsServerHighlightRuleMapper mapper;

    public HighlightRuleService(MsServerHighlightRuleMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 查询某主机生效的规则（主机规则 + 全局规则）。
     *
     * @param hostId 主机标识；为 null 或非正数时只返回全局规则
     * @return 规则列表，主机规则在前
     */
    public List<MsServerHighlightRule> list(Long hostId) {
        long target = hostId == null ? 0L : hostId;
        if (target <= 0L) {
            return listOwned(0L);
        }
        List<MsServerHighlightRule> hostRules = listOwned(target);
        List<MsServerHighlightRule> globalRules = listOwned(0L);
        List<MsServerHighlightRule> merged = new ArrayList<>(hostRules.size() + globalRules.size());
        merged.addAll(hostRules);
        merged.addAll(globalRules);
        return merged;
    }

    /**
     * 只查询某个归属（主机或全局）自己的规则。
     *
     * @param hostId 主机标识，0 表示全局
     * @return 规则列表，按优先级降序
     */
    public List<MsServerHighlightRule> listOwned(Long hostId) {
        long target = hostId == null ? 0L : hostId;
        return mapper.selectList(new LambdaQueryWrapper<MsServerHighlightRule>()
                .eq(MsServerHighlightRule::getHostId, target)
                .orderByDesc(MsServerHighlightRule::getPriority));
    }

    /**
     * 新增或更新一条规则，未设置的字段补默认值。
     *
     * @param rule 规则
     * @return 落库后的规则
     */
    public MsServerHighlightRule save(MsServerHighlightRule rule) {
        if (rule.getEnabled() == null) {
            rule.setEnabled(1);
        }
        if (rule.getPriority() == null) {
            rule.setPriority(0);
        }
        if (rule.getHidden() == null) {
            rule.setHidden(0);
        }
        if (rule.getBold() == null) {
            rule.setBold(0);
        }
        if (rule.getId() == null) {
            mapper.insert(rule);
        } else {
            mapper.updateById(rule);
        }
        return rule;
    }

    /**
     * 删除一条规则。
     *
     * @param id 规则标识
     */
    public void delete(Long id) {
        mapper.deleteById(id);
    }
}
