package com.chua.starter.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.common.support.annotation.Ignore;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.lang.json.Json;
import com.chua.socket.support.session.SocketSessionTemplate;
import com.chua.starter.entity.system.SysOrnament;
import com.chua.starter.entity.system.SysUserAvatarOutfit;
import com.chua.starter.entity.system.SysUserOrnament;
import com.chua.starter.entity.system.SysUserOrnamentGrant;
import com.chua.starter.oauth.client.support.annotation.UserValue;
import com.chua.starter.system.mapper.SysOrnamentMapper;
import com.chua.starter.system.mapper.SysUserAvatarOutfitMapper;
import com.chua.starter.system.mapper.SysUserOrnamentGrantMapper;
import com.chua.starter.system.mapper.SysUserOrnamentMapper;
import com.chua.starter.system.pojo.ornament.AvatarOutfitRequest;
import com.chua.starter.system.pojo.ornament.OrnamentAcquireRequest;
import com.chua.starter.system.pojo.ornament.OrnamentWearRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 饰品接口
 *
 * <p>饰品是「账号级」装扮：服务端下发目录，用户按槽位佩戴一件。
 * 目录项分两种获取方式：{@code default} 人人可戴，{@code limited} 需先领取。</p>
 *
 * <p>四条口径：</p>
 * <ul>
 *   <li>目标用户一律取令牌里的 {@code sysUserId}，不接受请求体指定他人；</li>
 *   <li>槽位与目录项的 slot 必须一致，避免把昵称牌戴到头像上；</li>
 *   <li>目录项必须启用：下架后即使库里有佩戴记录也不再下发；</li>
 *   <li>领取记录或目录项过期后：不再允许佩戴，已戴的自动从下发结果里消失。</li>
 * </ul>
 *
 * @author CH
 * @since 4.0.0
 */
@Slf4j
@Tag(name = "饰品接口")
@RestController
@RequestMapping("/v2/ornament")
@RequiredArgsConstructor
@Ignore
public class SysOrnamentController {

    /** 目录启用状态 */
    private static final int STATUS_ENABLED = 1;

    /** 允许的槽位，与前端 OrnamentSlot 一致 */
    private static final Set<String> SLOTS = Set.of("avatar", "nameplate");

    /** 需要先领取的获取方式 */
    private static final String ACQUIRE_LIMITED = "limited";

    /** 推送使用的协议事件名（前端订阅 message 事件后按 module/event 分发） */
    private static final String PROTOCOL_EVENT = "message";

    /** 饰品模块标识（前端 subscribe("ornament", ...)） */
    private static final String ORNAMENT_MODULE = "ornament";

    /** 新饰品上架事件名 */
    private static final String RELEASE_EVENT = "release";

    /** 每人最多保存的搭配方案数 */
    private static final int MAX_OUTFITS = 20;

    private final SysOrnamentMapper ornamentMapper;
    private final SysUserOrnamentMapper userOrnamentMapper;
    private final SysUserOrnamentGrantMapper grantMapper;
    private final SysUserAvatarOutfitMapper outfitMapper;

    /**
     * 套接字会话模板（未接入 socket 时为空，不影响饰品主流程）
     */
    @Autowired(required = false)
    private SocketSessionTemplate socketSessionTemplate;

    /**
     * 饰品目录
     *
     * <p>只下发启用项，按排序号升序。远端不可用时前端用内置兜底清单。
     * 目录级过期时间随行下发，前端据此把「已过期」标出来。</p>
     *
     * @return 饰品目录
     */
    @GetMapping("/list")
    @Operation(summary = "饰品目录")
    public ReturnResult<List<SysOrnament>> list() {
        List<SysOrnament> list = ornamentMapper.selectList(
                new LambdaQueryWrapper<SysOrnament>()
                        .eq(SysOrnament::getSysOrnamentStatus, STATUS_ENABLED)
                        .orderByAsc(SysOrnament::getSysOrnamentSort)
                        .orderByAsc(SysOrnament::getSysOrnamentId));
        return ReturnResult.ok(list);
    }

    /**
     * 我的佩戴
     *
     * <p>只返回仍然启用、槽位一致、且没有过期（目录 / 领取记录都算）的目录项；
     * 失效的佩戴记录在这里被自然过滤，前端据此收起对应挂件。</p>
     *
     * @param userId 当前用户
     * @return 当前佩戴的饰品（按槽位顺序）
     */
    @GetMapping("/mine")
    @Operation(summary = "我的饰品佩戴")
    public ReturnResult<List<SysOrnament>> mine(@UserValue("sysUserId") Long userId) {
        return ReturnResult.ok(readWorn(userId == null ? null : toUserId(userId)));
    }

    /**
     * 我的领取记录
     *
     * <p>返回全部领取记录（含已过期），前端按 {@code expireAt} 自己判断是否还能戴。</p>
     *
     * @param userId 当前用户
     * @return 领取记录
     */
    @GetMapping("/grants")
    @Operation(summary = "我的饰品领取记录")
    public ReturnResult<List<SysUserOrnamentGrant>> grants(@UserValue("sysUserId") Long userId) {
        if (userId == null) {
            return ReturnResult.ok(Collections.emptyList());
        }
        return ReturnResult.ok(readGrants(toUserId(userId)));
    }

    /**
     * 领取饰品
     *
     * <p>{@code acquire=default} 的饰品人人可戴，这里返回现有记录即可（幂等）；
     * {@code limited} 的饰品写入一条领取记录，过期时间取目录项的
     * {@code sys_ornament_expire}（为空即永久）。已过期的记录允许重新领取。</p>
     *
     * @param userId  当前用户
     * @param request 饰品ID
     * @return 操作后的领取记录
     */
    @PostMapping("/acquire")
    @Operation(summary = "领取饰品")
    public ReturnResult<List<SysUserOrnamentGrant>> acquire(
            @UserValue("sysUserId") Long userId,
            @RequestBody OrnamentAcquireRequest request) {
        if (userId == null) {
            return ReturnResult.illegal("请先登录");
        }
        if (request == null || request.getOrnamentId() == null) {
            return ReturnResult.illegal("参数不能为空");
        }
        Integer uid = toUserId(userId);
        SysOrnament item = ornamentMapper.selectById(request.getOrnamentId());
        if (item == null || !isEnabled(item)) {
            return ReturnResult.illegal("饰品不存在或已下架");
        }
        if (isCatalogExpired(item)) {
            return ReturnResult.illegal("饰品已过期");
        }
        SysUserOrnamentGrant grant = findGrant(uid, item.getSysOrnamentId());
        if (grant != null && !isExpired(grant.getExpireAt())) {
            return ReturnResult.ok(readGrants(uid));
        }
        if (grant == null) {
            grant = new SysUserOrnamentGrant();
            grant.setSysUserId(uid);
            grant.setSysOrnamentId(item.getSysOrnamentId());
            grant.setExpireAt(item.getSysOrnamentExpire());
            grantMapper.insert(grant);
        } else {
            grant.setExpireAt(item.getSysOrnamentExpire());
            grantMapper.updateById(grant);
        }
        return ReturnResult.ok(readGrants(uid));
    }

    /**
     * 佩戴 / 取下
     *
     * <p>{@code ornamentId} 为空时删掉该槽位的记录（即取下）；否则按
     * {@code (userId, slot)} upsert。返回值是操作后的完整佩戴列表，前端可直接覆盖本地状态。</p>
     *
     * @param userId  当前用户
     * @param request 槽位与饰品ID
     * @return 操作后的佩戴列表
     */
    @PutMapping("/mine")
    @Operation(summary = "佩戴/取下饰品")
    public ReturnResult<List<SysOrnament>> save(
            @UserValue("sysUserId") Long userId,
            @RequestBody OrnamentWearRequest request) {
        if (userId == null) {
            return ReturnResult.illegal("请先登录");
        }
        if (request == null) {
            return ReturnResult.illegal("参数不能为空");
        }
        String slot = trimToNull(request.getSlot());
        if (slot == null || !SLOTS.contains(slot)) {
            return ReturnResult.illegal("不支持的饰品槽位");
        }
        Integer uid = toUserId(userId);
        Integer ornamentId = request.getOrnamentId();

        if (ornamentId == null) {
            userOrnamentMapper.delete(
                    new LambdaQueryWrapper<SysUserOrnament>()
                            .eq(SysUserOrnament::getSysUserId, uid)
                            .eq(SysUserOrnament::getSysOrnamentSlot, slot));
            return ReturnResult.ok(readWorn(uid));
        }

        SysOrnament item = ornamentMapper.selectById(ornamentId);
        if (item == null || !isEnabled(item) || !Objects.equals(slot, item.getSysOrnamentSlot())) {
            return ReturnResult.illegal("饰品不存在或已下架");
        }
        if (isCatalogExpired(item)) {
            return ReturnResult.illegal("饰品已过期");
        }
        if (ACQUIRE_LIMITED.equals(item.getSysOrnamentAcquire()) && !hasValidGrant(uid, item)) {
            return ReturnResult.illegal("请先领取该饰品");
        }

        SysUserOrnament row = userOrnamentMapper.selectOne(
                new LambdaQueryWrapper<SysUserOrnament>()
                        .eq(SysUserOrnament::getSysUserId, uid)
                        .eq(SysUserOrnament::getSysOrnamentSlot, slot));
        if (row == null) {
            row = new SysUserOrnament();
            row.setSysUserId(uid);
            row.setSysOrnamentSlot(slot);
            row.setSysOrnamentId(ornamentId);
            userOrnamentMapper.insert(row);
        } else if (!Objects.equals(row.getSysOrnamentId(), ornamentId)) {
            row.setSysOrnamentId(ornamentId);
            userOrnamentMapper.updateById(row);
        }
        return ReturnResult.ok(readWorn(uid));
    }

    /**
     * 新增饰品目录项（管理端点）
     *
     * <p>上架一个新饰品：校验编码唯一、槽位合法后入库；成功后向全体在线用户
     * 广播 {@code ornament/release} 事件，前端据此刷新目录并提示新上架。</p>
     *
     * @param request 饰品目录项（编码、名称、槽位必填）
     * @return 新增后的目录项
     */
    @PostMapping
    @Operation(summary = "新增饰品目录项（管理）")
    public ReturnResult<SysOrnament> create(@RequestBody SysOrnament request) {
        if (request == null) {
            return ReturnResult.illegal("参数不能为空");
        }
        String code = trimToNull(request.getSysOrnamentCode());
        String name = trimToNull(request.getSysOrnamentName());
        String slot = trimToNull(request.getSysOrnamentSlot());
        if (code == null || name == null || slot == null) {
            return ReturnResult.illegal("饰品编码、名称、槽位不能为空");
        }
        if (!SLOTS.contains(slot)) {
            return ReturnResult.illegal("不支持的饰品槽位");
        }
        SysOrnament exists = ornamentMapper.selectOne(
                new LambdaQueryWrapper<SysOrnament>()
                        .eq(SysOrnament::getSysOrnamentCode, code));
        if (exists != null) {
            return ReturnResult.illegal("饰品编码已存在");
        }
        if (request.getSysOrnamentStatus() == null) {
            request.setSysOrnamentStatus(STATUS_ENABLED);
        }
        if (request.getSysOrnamentAcquire() == null) {
            request.setSysOrnamentAcquire("default");
        }
        request.setSysOrnamentCode(code);
        request.setSysOrnamentName(name);
        request.setSysOrnamentSlot(slot);
        ornamentMapper.insert(request);
        broadcastRelease(request);
        return ReturnResult.ok(request);
    }

    /**
     * 我的搭配方案列表
     *
     * @param userId 当前用户
     * @return 搭配方案（按保存时间倒序）
     */
    @GetMapping("/outfit/list")
    @Operation(summary = "我的搭配方案列表")
    public ReturnResult<List<SysUserAvatarOutfit>> outfitList(@UserValue("sysUserId") Long userId) {
        if (userId == null) {
            return ReturnResult.ok(Collections.emptyList());
        }
        return ReturnResult.ok(readOutfits(toUserId(userId)));
    }

    /**
     * 保存搭配方案（新增或更新自己的方案）
     *
     * <p>{@code id} 为空新增（每人最多 20 套），非空更新本人方案。
     * 方案内容：名称 + 头像框ID（0=不佩戴）+ 饰品编码列表（按佩戴顺序）。</p>
     *
     * @param userId  当前用户
     * @param request 方案内容
     * @return 保存后的方案列表（前端直接覆盖）
     */
    @PutMapping("/outfit")
    @Operation(summary = "保存搭配方案")
    public ReturnResult<List<SysUserAvatarOutfit>> outfitSave(
            @UserValue("sysUserId") Long userId,
            @RequestBody AvatarOutfitRequest request) {
        if (userId == null) {
            return ReturnResult.illegal("请先登录");
        }
        if (request == null) {
            return ReturnResult.illegal("参数不能为空");
        }
        Integer uid = toUserId(userId);
        String name = trimToNull(request.getName());
        if (name == null) {
            return ReturnResult.illegal("方案名称不能为空");
        }
        Integer frameId = request.getFrameId() == null ? Integer.valueOf(0) : request.getFrameId();
        String codes = joinCodes(request.getOrnamentCodes());

        if (request.getId() == null) {
            Long count = outfitMapper.selectCount(
                    new LambdaQueryWrapper<SysUserAvatarOutfit>()
                            .eq(SysUserAvatarOutfit::getSysUserId, uid));
            if (count != null && count >= MAX_OUTFITS) {
                return ReturnResult.illegal("搭配方案最多保存 " + MAX_OUTFITS + " 套");
            }
            SysUserAvatarOutfit outfit = new SysUserAvatarOutfit();
            outfit.setSysUserId(uid);
            outfit.setOutfitName(name);
            outfit.setFrameId(frameId);
            outfit.setOrnamentCodes(codes);
            outfitMapper.insert(outfit);
        } else {
            SysUserAvatarOutfit outfit = outfitMapper.selectById(request.getId());
            if (outfit == null || !Objects.equals(outfit.getSysUserId(), uid)) {
                return ReturnResult.illegal("搭配方案不存在");
            }
            outfit.setOutfitName(name);
            outfit.setFrameId(frameId);
            outfit.setOrnamentCodes(codes);
            outfitMapper.updateById(outfit);
        }
        return ReturnResult.ok(readOutfits(uid));
    }

    /**
     * 删除搭配方案（只能删自己的）
     *
     * @param userId 当前用户
     * @param id     方案ID
     * @return 删除后的方案列表
     */
    @DeleteMapping("/outfit/{id}")
    @Operation(summary = "删除搭配方案")
    public ReturnResult<List<SysUserAvatarOutfit>> outfitDelete(
            @UserValue("sysUserId") Long userId,
            @PathVariable("id") Integer id) {
        if (userId == null) {
            return ReturnResult.illegal("请先登录");
        }
        if (id == null) {
            return ReturnResult.illegal("参数不能为空");
        }
        Integer uid = toUserId(userId);
        SysUserAvatarOutfit outfit = outfitMapper.selectById(id);
        if (outfit != null && Objects.equals(outfit.getSysUserId(), uid)) {
            outfitMapper.deleteById(id);
        }
        return ReturnResult.ok(readOutfits(uid));
    }

    /**
     * 读取当前佩戴
     *
     * @param userId 用户ID，可为空
     * @return 启用中、槽位一致、未过期的饰品列表
     */
    private List<SysOrnament> readWorn(Integer userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        List<SysUserOrnament> rows = userOrnamentMapper.selectList(
                new LambdaQueryWrapper<SysUserOrnament>()
                        .eq(SysUserOrnament::getSysUserId, userId));
        if (rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<Integer> ids = rows.stream()
                .map(SysUserOrnament::getSysOrnamentId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Integer, SysOrnament> byId = ornamentMapper.selectByIds(ids).stream()
                .filter(this::isEnabled)
                .collect(Collectors.toMap(
                        SysOrnament::getSysOrnamentId,
                        item -> item,
                        (left, right) -> left));
        Map<Integer, SysUserOrnamentGrant> grantByOrnament = readGrants(userId).stream()
                .collect(Collectors.toMap(
                        SysUserOrnamentGrant::getSysOrnamentId,
                        Function.identity(),
                        (left, right) -> left));

        List<SysOrnament> worn = new ArrayList<>();
        for (SysUserOrnament row : rows) {
            SysOrnament item = byId.get(row.getSysOrnamentId());
            if (item == null || !Objects.equals(row.getSysOrnamentSlot(), item.getSysOrnamentSlot())) {
                continue;
            }
            // 过期即摘下：目录下架时间或领取记录过期都算
            if (isCatalogExpired(item)) {
                continue;
            }
            if (ACQUIRE_LIMITED.equals(item.getSysOrnamentAcquire()) && !isGrantValid(grantByOrnament.get(item.getSysOrnamentId()))) {
                continue;
            }
            worn.add(item);
        }
        return worn;
    }

    /**
     * 读取用户的搭配方案（按保存时间倒序）
     *
     * @param userId 用户ID，可为空
     * @return 方案列表
     */
    private List<SysUserAvatarOutfit> readOutfits(Integer userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return outfitMapper.selectList(
                new LambdaQueryWrapper<SysUserAvatarOutfit>()
                        .eq(SysUserAvatarOutfit::getSysUserId, userId)
                        .orderByDesc(SysUserAvatarOutfit::getSysUserAvatarOutfitId));
    }

    /**
     * 饰品编码列表转库内存储格式（逗号分隔，去空白去重保序）
     *
     * @param codes 编码列表
     * @return 逗号分隔字符串；空列表返回 null
     */
    private String joinCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return null;
        }
        String joined = codes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .collect(Collectors.joining(","));
        return joined.isEmpty() ? null : joined;
    }

    /**
     * 广播新饰品上架事件（socket 未接入时静默跳过）
     *
     * @param item 新上架的饰品
     */
    private void broadcastRelease(SysOrnament item) {
        if (socketSessionTemplate == null) {
            return;
        }
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("id", item.getSysOrnamentId());
            data.put("code", item.getSysOrnamentCode());
            data.put("name", item.getSysOrnamentName());
            data.put("slot", item.getSysOrnamentSlot());
            data.put("createTime", item.getCreateTime());
            String body = Json.toJson(Map.of(
                    "module", ORNAMENT_MODULE,
                    "event", RELEASE_EVENT,
                    "data", data));
            socketSessionTemplate.send(PROTOCOL_EVENT, body);
        } catch (Exception e) {
            log.warn("饰品上架广播失败: {}", e.getMessage());
        }
    }

    /**
     * 读取用户的全部领取记录
     *
     * @param userId 用户ID
     * @return 领取记录
     */
    private List<SysUserOrnamentGrant> readGrants(Integer userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return grantMapper.selectList(
                new LambdaQueryWrapper<SysUserOrnamentGrant>()
                        .eq(SysUserOrnamentGrant::getSysUserId, userId)
                        .orderByDesc(SysUserOrnamentGrant::getSysUserOrnamentGrantId));
    }

    /**
     * 查一条领取记录
     *
     * @param userId     用户ID
     * @param ornamentId 饰品ID
     * @return 记录；不存在为 null
     */
    private SysUserOrnamentGrant findGrant(Integer userId, Integer ornamentId) {
        return grantMapper.selectOne(
                new LambdaQueryWrapper<SysUserOrnamentGrant>()
                        .eq(SysUserOrnamentGrant::getSysUserId, userId)
                        .eq(SysUserOrnamentGrant::getSysOrnamentId, ornamentId));
    }

    /**
     * 是否有可用的领取记录（针对需要领取的目录项）
     *
     * @param userId 用户ID
     * @param item   目录项
     * @return 未过期时为 true
     */
    private boolean hasValidGrant(Integer userId, SysOrnament item) {
        return isGrantValid(findGrant(userId, item.getSysOrnamentId()));
    }

    /**
     * 领取记录是否仍有效
     *
     * @param grant 记录，可为 null
     * @return 未过期时为 true
     */
    private boolean isGrantValid(SysUserOrnamentGrant grant) {
        return grant != null && !isExpired(grant.getExpireAt());
    }

    /**
     * 目录项是否已过期
     *
     * @param item 目录项
     * @return 已过期时为 true
     */
    private boolean isCatalogExpired(SysOrnament item) {
        return item != null && isExpired(item.getSysOrnamentExpire());
    }

    /**
     * 时间点是否已过
     *
     * @param time 时间点，null 表示永久
     * @return 已过期时为 true
     */
    private boolean isExpired(LocalDateTime time) {
        return time != null && !time.isAfter(LocalDateTime.now());
    }

    /**
     * 目录项是否启用
     *
     * @param item 目录项
     * @return 启用时为 true
     */
    private boolean isEnabled(SysOrnament item) {
        return item != null && Integer.valueOf(STATUS_ENABLED).equals(item.getSysOrnamentStatus());
    }

    /**
     * 字符串去空白，空串返回 null
     *
     * @param value 原值
     * @return 去空白后的值
     */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 令牌用户ID转库内类型
     *
     * @param userId 令牌用户ID
     * @return 整型用户ID
     */
    private Integer toUserId(Long userId) {
        return userId == null ? null : Math.toIntExact(userId);
    }
}
