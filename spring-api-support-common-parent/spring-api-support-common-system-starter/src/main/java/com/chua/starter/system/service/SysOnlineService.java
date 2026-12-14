package com.chua.starter.system.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.system.pojo.online.OnlineListVO;
import com.chua.starter.system.pojo.online.OnlineLoginHistoryVO;
import com.chua.starter.system.pojo.online.OnlineUserVO;

import java.util.List;

/**
 * 在线用户服务接口
 *
 * @since 2024/12/15
 * @author CH
 */
public interface SysOnlineService {

    /**
     * 获取在线用户列表（样本 + 总数 + 截断/历史可用标记）
     *
     * <p>取数失败直接抛异常由控制器走真实错误返回，不再吞成空列表；
     * 样本受上限限制，截断时 {@code truncated=true} 且 {@code total} 为未截断总数。</p>
     *
     * @param username 用户名（可选，模糊匹配）
     * @param ip       IP地址（可选，模糊匹配）
     * @param roleCode 角色编码（可选，按角色过滤）
     * @param deptId   部门ID（可选，按部门过滤）
     * @return 在线用户列表视图对象
     */
    OnlineListVO getOnlineUsers(String username, String ip, String roleCode, Integer deptId);

    /**
     * 获取在线用户数量（取数失败抛异常，不返回 0 冒充无人在线）
     *
     * @return 在线用户数量
     */
    Integer getOnlineCount();

    /**
     * 获取用户最近 N 天登录时间轴（按天补零）与全部登录 IP
     *
     * @param username 用户名
     * @param days     统计窗口天数，为空默认 30，最大 90
     * @return 登录时间轴，用户名为空时返回 null
     */
    OnlineLoginHistoryVO getLoginHistory(String username, Integer days);

    /**
     * 强制下线指定用户
     *
     * @param userId 用户标识
     * @return 操作结果
     */
    ReturnResult<Boolean> kickUser(String userId);

    /**
     * 批量强制下线用户
     *
     * @param userIds 用户标识列表
     * @return 成功下线的用户数量
     */
    ReturnResult<Integer> kickUsers(List<String> userIds);
}
