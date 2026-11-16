package com.chua.starter.tenant.server.provision;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.lang.json.Json;
import com.chua.common.support.utils.IdUtils;
import com.chua.socket.support.session.SocketSessionTemplate;
import com.chua.starter.common.support.utils.RequestUtils;
import com.chua.starter.tenant.entity.SysTenant;
import com.chua.starter.tenant.properties.TenantProperties;
import com.chua.starter.tenant.server.service.SysTenantService;
import com.chua.starter.tenant.server.support.TenantDataSourceResolver;
import com.chua.starter.tenant.server.support.TenantDatasourceInfo;
import com.chua.starter.tenant.server.support.TenantDatabaseAdminSynchronizer;
import com.chua.starter.tenant.server.support.TenantDatabaseInitializer;
import com.chua.starter.tenant.server.support.TenantDatabaseProvisioner;
import com.chua.starter.tenant.server.support.TenantPasswordCipher;
import com.chua.starter.tenant.server.sync.TenantServerSyncPublisher;
import com.chua.starter.tenant.server.provision.vo.TenantProvisionCapabilitiesVO;
import com.chua.starter.tenant.server.provision.vo.TenantProvisionStartVO;
import com.chua.starter.tenant.server.provision.vo.TenantProvisionStepDefinitionVO;
import com.chua.starter.tenant.server.provision.vo.TenantProvisionTaskVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 租户创建进度服务。
 *
 * <p>创建一个独立库租户要做七件事：校验参数、落平台记录、建库、建数据库账号、初始化业务表、
 * 同步租户库管理员、计算菜单。任何一步都可能耗时数十秒，同步等一个 HTTP 响应会超时，
 * 所以这里把流程放到虚拟线程里跑，每次状态变化推一帧给前端，接口本身只返回任务号。</p>
 *
 * <h2>几个刻意的取舍</h2>
 *
 * <ul>
 *   <li><b>取消只在步骤边界生效</b>：建库、建账号这类 DDL 无法安全中断，硬杀线程会留下
 *       半成品库或半成品授权。请求取消后置一个标记，当前步骤跑完再停，并在结果里说明
 *       「已写入的库/账号/记录需到数据库处理」。</li>
 *   <li><b>共享库租户不是故障</b>：没有登记库名/地址的租户本来就用平台主库，建库与建账号
 *       两步记为「已跳过」，任务照样成功。</li>
 *   <li><b>套接字不可用不影响创建</b>：推送失败只记 WARN，前端还能用
 *       {@code /v2/tenant/provision/status} 轮询同一份快照。</li>
 * </ul>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantProvisionService {

    /**
     * 套接字事件名
     */
    public static final String SOCKET_EVENT = "message";

    /**
     * 进度百分比：100 表示全部完成
     */
    private static final int PERCENTAGE_COMPLETE = 100;

    /**
     * 套接字所属模块；前端按它过滤消息
     */
    public static final String SOCKET_MODULE = "system";

    /**
     * 进度主题
     */
    public static final String SOCKET_TOPIC = "tenant:provision:progress";

    /**
     * 已结束任务的保留时长（毫秒）：30 分钟。前端刷新页面后还能看到刚才的结果。
     */
    private static final long TASK_TTL_MILLIS = 30L * 60 * 1000;

    /**
     * 超过该心跳间隔未刷新的 RUNNING 任务视为执行节点已失联。
     *
     * <p>执行节点每 30 秒刷新一次心跳，3 分钟足以跨过短暂 GC/网络抖动，
     * 又不会让异常退出的任务长时间悬挂。</p>
     */
    private static final long ORPHAN_HEARTBEAT_MILLIS = 3L * 60 * 1000;

    /**
     * 内存中最多保留的任务数；超出时先淘汰最早结束的
     */
    private static final int MAX_TASKS = 200;

    /**
     * 租户服务
     */
    private final SysTenantService sysTenantService;

    /**
     * 数据库 DDL 执行器
     */
    private final TenantDatabaseProvisioner tenantDatabaseProvisioner;

    /**
     * 租户库业务表初始化器
     */
    private final TenantDatabaseInitializer tenantDatabaseInitializer;

    /**
     * 租户库管理员同步器
     */
    private final TenantDatabaseAdminSynchronizer tenantDatabaseAdminSynchronizer;

    /**
     * 租户口令加解密
     */
    private final TenantPasswordCipher tenantPasswordCipher;

    /**
     * 租户配置
     */
    private final TenantProperties tenantProperties;

    /**
     * 租户库连接信息解析器（自填字段 / 数据源台账 / 平台自身实例）
     */
    private final TenantDataSourceResolver tenantDataSourceResolver;

    /**
     * 租户端同步发布器；未接入同步服务时为空
     */
    @Autowired(required = false)
    private TenantServerSyncPublisher syncPublisher;

    /**
     * 套接字会话模板；未接入套接字时为空，此时只在状态接口里看进度
     */
    @Autowired(required = false)
    private SocketSessionTemplate socketSessionTemplate;

    /**
     * 任务快照持久化（Redis 可用时）
     */
    private final TenantProvisionTaskStore taskStore;

    /**
     * 跨节点进度分发总线
     */
    private final TenantProvisionProgressBus progressBus;

    /**
     * 任务表
     */
    private final Map<String, TenantProvisionTask> tasks = new ConcurrentHashMap<>();

    /**
     * 任务 → 执行线程。
     *
     * <p>心跳不能只看任务状态：执行线程若因未捕获的 Error 退出，任务对象仍停在
     * RUNNING，JVM 也还活着。只有线程仍存活时才刷新心跳，失联任务才会在阈值后
     * 被其它节点/本节点收尾。</p>
     */
    private final Map<String, Thread> workers = new ConcurrentHashMap<>();

    /**
     * 创建进度能力说明。
     *
     * <p>前端据此决定是否订阅套接字、是否渲染「取消创建」。</p>
     *
     * @return 能力说明
     */
    public TenantProvisionCapabilitiesVO capabilities() {
        boolean socketReady = socketSessionTemplate != null && socketSessionTemplate.isReady();
        List<TenantProvisionStepDefinitionVO> stepVos = new ArrayList<>(4);
        for (Map<String, Object> definition : stepDefinitions()) {
            stepVos.add(new TenantProvisionStepDefinitionVO(
                    String.valueOf(definition.get("key")),
                    String.valueOf(definition.get("title")),
                    String.valueOf(definition.get("description"))));
        }
        return new TenantProvisionCapabilitiesVO(
                socketReady,
                socketReady ? socketSessionTemplate.protocol() : null,
                SOCKET_MODULE,
                SOCKET_TOPIC,
                taskStore.isPersistent() ? "redis" : "memory",
                progressBus.isClusterReady(),
                true,
                "/v2/tenant/provision/status",
                "/v2/tenant/provision/cancel",
                stepVos);
    }

    /**
     * 启动创建任务。
     *
     * @param sysTenant 租户信息
     * @return 任务快照，含 {@code taskId}
     */
    public TenantProvisionStartVO start(SysTenant sysTenant) {
        cleanExpired();
        TenantProvisionTask task = new TenantProvisionTask(IdUtils.createSimpleUuid());
        task.setTenantName(sysTenant.getSysTenantName());
        task.setTenantUsername(sysTenant.getSysTenantUsername());
        task.setInitiatorUserId(RequestUtils.getUserId());
        for (Map<String, Object> definition : stepDefinitions()) {
            task.getSteps().add(new TenantProvisionTask.Step(
                    String.valueOf(definition.get("key")),
                    String.valueOf(definition.get("title")),
                    String.valueOf(definition.get("description"))));
        }
        task.setCurrentTitle("准备开始");
        task.setCurrentDescription("即将为租户「" + safe(sysTenant.getSysTenantName()) + "」创建记录与独立数据库");
        task.appendDetail("开始创建租户「" + safe(sysTenant.getSysTenantName()) + "」，登录账号 "
                + safe(sysTenant.getSysTenantUsername()));
        tasks.put(task.getTaskId(), task);
        publish(task);
        // 虚拟线程：建库、建表、建账号都是阻塞 IO，不能占用 Tomcat 请求线程。
        // 先登记线程再启动，避免线程瞬间结束才 put 导致 workers 里留下死线程。
        Thread worker = Thread.ofVirtual()
                .name("tenant-provision-" + task.getTaskId())
                .unstarted(() -> {
                    try {
                        execute(task, sysTenant);
                    } finally {
                        workers.remove(task.getTaskId());
                    }
                });
        workers.put(task.getTaskId(), worker);
        worker.start();
        return new TenantProvisionStartVO(task.getTaskId(), task.getStatus().name(), task.toVo().steps());
    }

    /**
     * 请求取消任务。
     *
     * @param taskId 任务标识
     * @return 是否受理；任务不存在或已结束返回 false
     */
    public boolean cancel(String taskId) {
        TenantProvisionTask task = tasks.get(taskId);
        if (task == null) {
            // 多节点：任务可能由另一台节点执行，快照在 Redis 里；终端状态以快照为准。
            Map<String, Object> snapshot = taskStore.find(taskId);
            if (snapshot == null || Boolean.TRUE.equals(snapshot.get("finished"))) {
                return false;
            }
            boolean accepted = taskStore.requestCancel(taskId);
            log.info("[租户创建进度] 收到跨节点取消请求: taskId={}, accepted={}", taskId, accepted);
            return accepted;
        }
        if (task.isFinished()) {
            return false;
        }
        // 任务已被其它节点判定为执行节点失联并收尾，不再接受取消。
        if (taskStore.isReaped(taskId)) {
            return false;
        }
        boolean accepted = task.requestCancel();
        if (accepted) {
            taskStore.requestCancel(taskId);
            task.appendDetail("已收到取消请求，将在当前步骤结束后停止");
            publish(task);
        }
        log.info("[租户创建进度] 收到取消请求: taskId={}", taskId);
        return accepted;
    }

    /**
     * 查询任务快照。
     *
     * @param taskId 任务标识
     * @return 快照；任务不存在或已过期返回 null
     */
    public TenantProvisionTaskVO statusOf(String taskId) {
        TenantProvisionTask task = tasks.get(taskId);
        if (task != null) {
            // 任务已被其它节点判定为执行节点失联：Redis 里的 FAILED 是最终状态，
            // 即使本地线程恢复，也不能再让前端看到 RUNNING/SUCCESS。
            if (taskStore.isReaped(taskId)) {
                Map<String, Object> reaped = taskStore.find(taskId);
                if (reaped != null) {
                    return TenantProvisionTaskVO.fromMap(reaped);
                }
            }
            // 执行节点被判定失联后，Redis 里可能已经是 FAILED；本机快照可能还没来得及收尾，
            // 先以持久化的终态为准，避免前端一直看到 RUNNING。
            Map<String, Object> persisted = taskStore.find(taskId);
            if (persisted != null && Boolean.TRUE.equals(persisted.get("finished"))
                    && !task.isFinished()) {
                return TenantProvisionTaskVO.fromMap(persisted);
            }
            Map<String, Object> snapshot = snapshot(task);
            // 另一个节点写入的取消标记可能尚未被执行节点消费，状态接口先按标记修正。
            if (taskStore.isCancelRequested(taskId)) {
                snapshot.put("cancellable", false);
            }
            return TenantProvisionTaskVO.fromMap(snapshot);
        }
        // 本节点没有执行这个任务：从 Redis 读取其它节点写的快照。
        return TenantProvisionTaskVO.fromMap(taskStore.find(taskId));
    }

    /**
     * 依次执行创建步骤。
     *
     * <p>步骤失败即终止：后面的步骤依赖前一步的结果（没建库谈不上建账号），继续跑只会
     * 产生一串误导性的错误。</p>
     *
     * @param task      任务
     * @param sysTenant 租户信息
     */
    private void execute(TenantProvisionTask task, SysTenant sysTenant) {
        List<TenantProvisionTask.Step> steps = task.getSteps();
        int total = steps.size();
        int index = 0;
        SysTenant saved;
        try {
            if (!begin(task, index, total)) {
                cancelled(task, index);
                return;
            }
            applyDefaultDbHost(sysTenant);
            String error = validateRequest(sysTenant);
            if (error != null) {
                fail(task, index, error);
                return;
            }
            done(task, index, "租户名称、账号、密码等必填信息校验通过");

            index = 1;
            if (!begin(task, index, total)) {
                cancelled(task, index);
                return;
            }
            ReturnResult<SysTenant> savedResult = sysTenantService.saveRecordForSysTenant(sysTenant);
            if (!savedResult.isOk()) {
                fail(task, index, "保存租户记录失败：" + savedResult.getMsg());
                return;
            }
            saved = savedResult.getData();
            task.setTenantId(saved.getSysTenantId());
            done(task, index, "租户记录已写入，标识 " + saved.getSysTenantId());

            String sqlPassword = tenantPasswordCipher.decrypt(saved.getSysTenantSqlPassword());
            String adminPassword = tenantPasswordCipher.decrypt(saved.getSysTenantPassword());
            // 引用型租户（台账 / 平台自身实例）的实例信息由解析器给出；自填型沿用旧字段口径
            TenantDatasourceInfo dbInfo = tenantDataSourceResolver.resolve(saved);
            boolean separateDb = dbInfo != null;

            index = 2;
            if (!begin(task, index, total)) {
                cancelled(task, index);
                return;
            }
            if (!separateDb) {
                skip(task, index, "未登记独立库（与平台共用主库），无需建库");
            } else if (!tenantDatabaseProvisioner.isAvailable(saved)) {
                skip(task, index, "未解析到可用的建库实例（检查实例来源、库名与数据库账号），跳过建库；"
                        + "可在租户库配置里补齐后重试。");
            } else {
                if (!tenantDatabaseProvisioner.isSafeIdentifier(saved.getSysTenantDbname())
                        || !tenantDatabaseProvisioner.isSafeIdentifier(saved.getSysTenantSqlUsername())) {
                    fail(task, index, "库名或数据库账号含非法字符（只允许字母、数字、下划线）");
                    return;
                }
                tenantDatabaseProvisioner.createDatabase(saved, saved.getSysTenantDbname());
                done(task, index, "已创建数据库 " + saved.getSysTenantDbname());
            }

            index = 3;
            if (!begin(task, index, total)) {
                cancelled(task, index);
                return;
            }
            if (!separateDb) {
                skip(task, index, "沿用租户自带数据库账号");
            } else if (!tenantDatabaseProvisioner.isAvailable(saved)) {
                skip(task, index, "无法解析管理连接（实例来源 / 管理权限不可用），跳过建账号");
            } else {
                tenantDatabaseProvisioner.createAccount(saved, saved.getSysTenantDbname(), sqlPassword);
                tenantDatabaseProvisioner.verify(saved, sqlPassword);
                done(task, index, "已为 " + saved.getSysTenantSqlUsername() + " 授权 " + saved.getSysTenantDbname());
            }

            index = 4;
            if (!begin(task, index, total)) {
                cancelled(task, index);
                return;
            }
            TenantDatabaseInitializer.InitResult initResult = tenantDatabaseInitializer.initialize(saved, sqlPassword);
            if (initResult.isSuccess()) {
                done(task, index, "业务表初始化完成：" + initResult.message());
            } else if (initResult.status() == TenantDatabaseInitializer.InitResult.Status.SKIPPED) {
                skip(task, index, "已跳过：" + initResult.message());
            } else {
                fail(task, index, "业务表初始化失败：" + initResult.message());
                return;
            }

            index = 5;
            if (!begin(task, index, total)) {
                cancelled(task, index);
                return;
            }
            TenantDatabaseAdminSynchronizer.Result adminResult = tenantDatabaseAdminSynchronizer.sync(saved, adminPassword);
            if (adminResult.isSynced()) {
                done(task, index, "管理员账号已同步：" + adminResult.message());
            } else if (adminResult.status() == TenantDatabaseAdminSynchronizer.Result.Status.SKIPPED) {
                skip(task, index, adminResult.message());
            } else {
                fail(task, index, "管理员账号同步失败：" + adminResult.message());
                return;
            }

            index = 6;
            if (!begin(task, index, total)) {
                cancelled(task, index);
                return;
            }
            if (syncPublisher == null) {
                skip(task, index, "未接入租户端同步（未启用同步服务），租户端上线后可调用「重置菜单」补偿");
            } else {
                syncPublisher.publishTenantUpdate(saved);
                sysTenantService.resetMenuForSysTenant(saved.getSysTenantId());
                done(task, index, "已推送租户信息与按订阅计算的菜单");
            }

            index = 7;
            begin(task, index, total);
            done(task, index, "租户创建完成");
            synchronized (task) {
                task.setStatus(TenantProvisionTask.Status.SUCCESS);
                task.setPercentage(PERCENTAGE_COMPLETE);
                task.setCurrentKey("done");
                task.setCurrentTitle("创建完成");
                task.setCurrentDescription("租户「" + safe(saved.getSysTenantName()) + "」已就绪");
                task.setMessage("租户「" + safe(saved.getSysTenantName()) + "」（" + safe(saved.getSysTenantUsername())
                        + "）创建成功，数据范围：" + (separateDb
                        ? "独立库 " + safe(saved.getSysTenantDbname())
                        : "与平台共享主库"));
                task.setFinishTime(System.currentTimeMillis());
                task.appendDetail(task.getMessage());
            }
            publish(task);
            log.info("[租户创建进度] 创建完成: taskId={}, tenantId={}", task.getTaskId(), saved.getSysTenantId());
        } catch (Exception e) {
            log.error("[租户创建进度] 创建异常: taskId={}", task.getTaskId(), e);
            fail(task, Math.min(index, total - 1), "创建异常：" + e.getMessage());
        }
    }

    /**
     * 进入某一步骤。
     *
     * @param task  任务
     * @param index 步骤序号
     * @param total 步骤总数
     * @return 继续执行返回 true；已请求取消返回 false
     */
    private boolean begin(TenantProvisionTask task, int index, int total) {
        if (task.isCancelRequested() || taskStore.isCancelRequested(task.getTaskId())
                || taskStore.isReaped(task.getTaskId())) {
            // 共享标记可能来自其它节点；同步回本地标记，后续 cancelled() 会正确收尾。
            task.requestCancel();
            return false;
        }
        TenantProvisionTask.Step step = task.getSteps().get(index);
        synchronized (task) {
            step.setStatus(TenantProvisionTask.StepStatus.RUNNING);
            step.setStartTime(System.currentTimeMillis());
            task.setStatus(TenantProvisionTask.Status.RUNNING);
            task.setCurrentKey(step.getKey());
            task.setCurrentTitle(step.getTitle());
            task.setCurrentDescription(step.getDescription());
            task.updatePercentage(index, total);
            task.appendDetail("开始：" + step.getTitle() + " —— " + step.getDescription());
        }
        publish(task);
        return true;
    }

    /**
     * 标记步骤完成。
     *
     * @param task   任务
     * @param index  步骤序号
     * @param detail 结果说明
     */
    private void done(TenantProvisionTask task, int index, String detail) {
        TenantProvisionTask.Step step = task.getSteps().get(index);
        synchronized (task) {
            step.setStatus(TenantProvisionTask.StepStatus.SUCCESS);
            step.setDetail(detail);
            step.setEndTime(System.currentTimeMillis());
            task.appendDetail(step.getTitle() + "：" + detail);
        }
        publish(task);
    }

    /**
     * 标记步骤跳过。
     *
     * @param task   任务
     * @param index  步骤序号
     * @param reason 跳过原因
     */
    private void skip(TenantProvisionTask task, int index, String reason) {
        TenantProvisionTask.Step step = task.getSteps().get(index);
        synchronized (task) {
            step.setStatus(TenantProvisionTask.StepStatus.SKIPPED);
            step.setDetail(reason);
            step.setEndTime(System.currentTimeMillis());
            task.appendDetail(step.getTitle() + "：已跳过 —— " + reason);
        }
        publish(task);
    }

    /**
     * 标记步骤失败并结束任务。
     *
     * @param task   任务
     * @param index  步骤序号
     * @param reason 失败原因
     */
    private void fail(TenantProvisionTask task, int index, String reason) {
        TenantProvisionTask.Step step = task.getSteps().get(index);
        synchronized (task) {
            step.setStatus(TenantProvisionTask.StepStatus.ERROR);
            step.setDetail(reason);
            step.setEndTime(System.currentTimeMillis());
            task.setStatus(TenantProvisionTask.Status.FAILED);
            task.setCurrentKey(step.getKey());
            task.setCurrentTitle("创建失败");
            task.setCurrentDescription(reason);
            task.setMessage(reason);
            task.setFinishTime(System.currentTimeMillis());
            task.appendDetail(step.getTitle() + "：失败 —— " + reason);
        }
        publish(task);
        log.warn("[租户创建进度] 创建失败: taskId={}, reason={}", task.getTaskId(), reason);
    }

    /**
     * 标记任务已取消。
     *
     * @param task  任务
     * @param index 取消时所在的步骤序号
     */
    private void cancelled(TenantProvisionTask task, int index) {
        synchronized (task) {
            for (int i = index; i < task.getSteps().size(); i++) {
                task.getSteps().get(i).setStatus(TenantProvisionTask.StepStatus.CANCELLED);
            }
            task.setStatus(TenantProvisionTask.Status.CANCELLED);
            task.setCurrentTitle("已取消");
            task.setCurrentDescription("用户取消，未执行的步骤已停止");
            task.setMessage("租户创建已取消。已完成的步骤保留（已写入的库/账号/记录需到数据库处理）。");
            task.setFinishTime(System.currentTimeMillis());
            task.appendDetail(task.getMessage());
        }
        publish(task);
        log.info("[租户创建进度] 任务已取消: taskId={}", task.getTaskId());
    }

    /**
     * 未填库地址时补成平台管理连接的地址。
     *
     * <p>前端只填库名、账号、口令，三者齐全即视为「要独立库」；地址由后端按
     * {@code datasource-routing-admin-url} 推导，避免让用户填一个平台侧的内部地址。</p>
     *
     * @param sysTenant 租户信息
     */
    private void applyDefaultDbHost(SysTenant sysTenant) {
        if (sysTenant == null || !hasText(sysTenant.getSysTenantDbname())) {
            return;
        }
        Long datasourceId = sysTenant.getSysTenantDatasourceId();
        if (datasourceId != null && datasourceId != 0L) {
            // 引用型：实例地址与账号口令由解析器按台账 / 平台自身实例给出，
            // 不回填自填字段，避免在租户记录里留一份与实例现状脱节的旧地址
            return;
        }
        if (!hasText(sysTenant.getSysTenantSqlUsername())
                || !hasText(sysTenant.getSysTenantSqlPassword())) {
            return;
        }
        if (hasText(sysTenant.getSysTenantHost()) || hasText(sysTenant.getSysTenantIp())) {
            return;
        }
        sysTenant.setSysTenantHost(resolveAdminHost());
    }

    /**
     * 从管理连接地址里取出主机名。
     *
     * @return 主机名；配置缺失时返回 {@code 127.0.0.1}
     */
    private String resolveAdminHost() {
        String url = tenantProperties == null || tenantProperties.getServer() == null
                ? null
                : tenantProperties.getServer().getDatasourceRoutingAdminUrl();
        if (hasText(url)) {
            int start = url.indexOf("//");
            String rest = start < 0 ? url : url.substring(start + 2);
            int slash = rest.indexOf('/');
            String hostPort = slash < 0 ? rest : rest.substring(0, slash);
            int colon = hostPort.indexOf(':');
            String host = colon < 0 ? hostPort : hostPort.substring(0, colon);
            if (hasText(host)) {
                return host.trim();
            }
        }
        return "127.0.0.1";
    }

    /**
     * 校验创建参数。
     *
     * @param sysTenant 租户信息
     * @return 校验错误；通过返回 null
     */
    private String validateRequest(SysTenant sysTenant) {
        if (sysTenant == null) {
            return "租户参数为空";
        }
        if (!hasText(sysTenant.getSysTenantName())) {
            return "租户名称不能为空";
        }
        if (!hasText(sysTenant.getSysTenantUsername())) {
            return "租户账号不能为空";
        }
        if (!hasText(sysTenant.getSysTenantPassword())) {
            return "租户密码不能为空";
        }
        boolean anySql = hasText(sysTenant.getSysTenantDbname())
                || hasText(sysTenant.getSysTenantSqlUsername())
                || hasText(sysTenant.getSysTenantSqlPassword());
        boolean allSql = hasText(sysTenant.getSysTenantDbname())
                && hasText(sysTenant.getSysTenantSqlUsername())
                && hasText(sysTenant.getSysTenantSqlPassword());
        // 引用型（台账 / 平台自身实例）：实例地址与账号口令都由实例提供，
        // 租户只需给库名，不该再要求填账号口令（否则等于让用户重复录入一遍实例凭据）
        Long datasourceId = sysTenant.getSysTenantDatasourceId();
        boolean selectedInstance = datasourceId != null && datasourceId != 0L;
        if (selectedInstance && !hasText(sysTenant.getSysTenantDbname())) {
            return "选择了数据库实例：必须填写该租户要用的库名";
        }
        // 配置期就把「引用的实例根本不可用」挡住：否则租户会创建成功，
        // 之后每个请求都被 fail-closed 拒绝（503），问题要到用户登录时才暴露。
        if (selectedInstance && tenantDataSourceResolver.resolve(sysTenant) == null) {
            return "所选数据库实例不可用（数据源不存在、已停用，或平台实例地址未配置），请重新选择实例来源";
        }
        if (anySql && !allSql && !selectedInstance) {
            return "独立库信息不完整：库名、数据库账号、数据库密码必须同时填写（留空表示与平台共用主库）";
        }
        return null;
    }

    /**
     * 推送一帧进度。
     *
     * @param task 任务
     */
    private void publish(TenantProvisionTask task) {
        // 任务已被判定失联并收尾：不再把旧线程的 RUNNING 帧推给前端。
        if (taskStore.isReaped(task.getTaskId())) {
            return;
        }
        // 快照先落持久化存储：即使套接字未接入或当前节点稍后宕机，
        // 另一台节点仍能通过 status 接口拿到同一份进度。
        Map<String, Object> snapshot = snapshot(task);
        taskStore.save(snapshot);
        // 本机推送 + Redis 跨节点分发都在总线内完成；Redis 不可用时只推本机。
        progressBus.publish(snapshot, task.getInitiatorUserId());
    }

    /**
     * 生成带执行节点心跳的任务快照。
     *
     * <p>{@code heartbeatTime} 由定时任务刷新；其它节点据此识别“执行节点已经消失”的
     * RUNNING 任务，而不是让它一直挂在进度弹窗里。</p>
     *
     * @param task 任务
     * @return 带节点元数据的快照
     */
    private Map<String, Object> snapshot(TenantProvisionTask task) {
        Map<String, Object> snapshot = task.toVo().toMap();
        snapshot.put("ownerNode", progressBus.nodeId());
        snapshot.put("heartbeatTime", System.currentTimeMillis());
        return snapshot;
    }

    /**
     * 刷新本节点正在执行任务的心跳。
     *
     * <p>只写持久化存储，不再重复推套接字：前端不需要因为心跳收到额外的进度帧。</p>
     */
    @Scheduled(fixedDelay = 30_000L, initialDelay = 30_000L)
    public void heartbeatActiveTasks() {
        for (TenantProvisionTask task : tasks.values()) {
            Thread worker = workers.get(task.getTaskId());
            if (!task.isFinished()
                    && worker != null
                    && worker.isAlive()
                    && !taskStore.isReaped(task.getTaskId())) {
                taskStore.save(snapshot(task));
            }
        }
    }

    /**
     * 清理执行节点已经失联的 RUNNING 任务。
     *
     * <p>每个节点都会执行本检查；快照里的 {@code ownerNode} 和 {@code heartbeatTime}
     * 由执行节点持续刷新。超过阈值没有心跳的任务会被标记为失败，避免进程异常退出后
     * 前端一直停在“进行中”。</p>
     */
    @Scheduled(fixedDelay = 60_000L, initialDelay = 120_000L)
    public void reapOrphanedTasks() {
        int reaped = taskStore.reapOrphaned(System.currentTimeMillis() - ORPHAN_HEARTBEAT_MILLIS);
        if (reaped > 0) {
            log.warn("[租户创建进度] 已收尾失联任务 {} 个", reaped);
        }
    }

    /**
     * 步骤定义。
     *
     * @return 步骤定义列表
     */
    private List<Map<String, Object>> stepDefinitions() {
        List<Map<String, Object>> steps = new ArrayList<>(8);
        steps.add(step("validate", "校验租户参数",
                "检查租户名称、账号、密码；独立库字段要么全填、要么全空（全空=与平台共用主库）"));
        steps.add(step("save", "保存租户记录",
                "写入 sys_tenant，密码列加密保存（同步下发时再还原）"));
        steps.add(step("database", "创建独立数据库",
                "对登记的空库地址执行 CREATE DATABASE IF NOT EXISTS（utf8mb4），已存在时复用"));
        steps.add(step("account", "创建数据库账号并授权",
                "CREATE USER / ALTER USER / GRANT ALL ON 该库，并用一次真实连接校验"));
        steps.add(step("schema", "初始化租户库业务表",
                "执行与平台同一批 db/init 脚本，版本记录在租户库 sys_database_version，可重复执行"));
        steps.add(step("admin", "同步租户库管理员",
                "把平台租户账号写进租户库 sys_user 并绑定超级管理员角色，租户用同一账号登录自己的库"));
        steps.add(step("menu", "计算租户信息与菜单",
                "按租户订阅服务计算菜单，并推送给已上线的租户端"));
        steps.add(step("done", "完成", "汇总本次创建结果"));
        return steps;
    }

    /**
     * 构造一个步骤定义。
     *
     * @param key         步骤标识
     * @param title       步骤标题
     * @param description 步骤说明
     * @return 步骤定义
     */
    private Map<String, Object> step(String key, String title, String description) {
        Map<String, Object> map = new LinkedHashMap<>(4);
        map.put("key", key);
        map.put("title", title);
        map.put("description", description);
        return map;
    }

    /**
     * 清理过期与超量的任务。
     */
    @Scheduled(fixedDelay = 60_000L, initialDelay = 60_000L)
    public void cleanExpiredTask() {
        cleanExpired();
    }

    /**
     * 清理已完成的过期任务；数量仍超上限时按完成时间最旧优先淘汰。
     */
    private void cleanExpired() {
        long deadline = System.currentTimeMillis() - TASK_TTL_MILLIS;
        tasks.entrySet().removeIf(entry -> entry.getValue().getFinishTime() != null
                && entry.getValue().getFinishTime() < deadline);
        if (tasks.size() <= MAX_TASKS) {
            return;
        }
        List<String> finished = new ArrayList<>();
        for (Map.Entry<String, TenantProvisionTask> entry : tasks.entrySet()) {
            if (entry.getValue().getFinishTime() == null) {
                continue;
            }
            finished.add(entry.getKey());
        }
        finished.sort(Comparator.comparing(key -> tasks.get(key).getFinishTime()));
        Iterator<String> iterator = finished.iterator();
        while (tasks.size() > MAX_TASKS && iterator.hasNext()) {
            tasks.remove(iterator.next());
        }
    }

    /**
     * 是否包含文本。
     *
     * @param value 待判断值
     * @return 非空白返回 true
     */
    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * 空值转空串，避免前端显示 {@code null}。
     *
     * @param value 原始值
     * @return 非空字符串
     */
    private String safe(String value) {
        return value == null ? "" : value;
    }
}
