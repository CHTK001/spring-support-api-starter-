package com.chua.starter.server.support.enums;

/**
 * 进程控制动作。
 *
 * <p>只包含「改变运行态但不结束进程」的两类操作；结束、重启等会销毁进程句柄的动作
 * 另走独立接口，不混进本枚举，避免调用方在一个动作集合里既做可逆操作又做不可逆操作。</p>
 *
 * <p>{@link #getDesc()} 返回可直接展示给用户的中文描述，前端不必再维护一份映射表。</p>
 *
 * @author CH
 * @since 4.0.0.56
 */
public enum ProcessAction {

    /**
     * 挂起：冻结全部线程，进程仍驻留内存
     */
    SUSPEND("挂起"),

    /**
     * 恢复：解除挂起
     */
    RESUME("恢复");

    /**
     * 中文描述
     */
    private final String desc;

    ProcessAction(String desc) {
        this.desc = desc;
    }

    /**
     * 动作的中文描述。
     *
     * @return 中文描述，如「挂起」
     */
    public String getDesc() {
        return desc;
    }
}
