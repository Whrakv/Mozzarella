package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.item.ModDataComponents;
import com.mozzarella.item.ModDataComponents.FakeItem;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.content.gui.PlayerBodyEntityContainer;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.util.ShopEntry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.noellesroles.init.ModItems;
import org.agmas.noellesroles.utils.RoleUtils;

/**
 * 宝生玛格的全部事件接线：两条【模仿·伪声】技能定义、【模仿·痕迹】的商店条目与假玩家、
 * 「虚假物品」的商店条目与清扫、以及【魔力】的每刻恢复。
 *
 * <h3>【模仿·伪声】（技能键），切换键换音效</h3>
 * <p>两条音效各注册成一个技能定义，<b>都不带 {@code shifted} / {@code modeSwitch}</b>——
 * 这样切换键走的正是宿主那套"多技能循环"（{@code RoleSkill.selectSkill}，
 * 与夏目安安的三态洗脑同一机制）：按切换键在两条之间轮换，按技能键放当前选中的那条。
 * 音效在自己的位置、按 {@code 半径 / 16} 当音量发出去——原版音效包的传播范围就是
 * "音量 × 16 格"，所以半径内的玩家才收得到（投稿表：传播距离为半径 18 格）。</p>
 *
 * <h3>【模仿·痕迹】</h3>
 * <p>条目走 {@link ModShopEntries#instantAction}：买下即生效、不发道具，
 * 所以"魔力不够"时直接返回 false——<b>购买不成立、钱也不扣</b>（宿主 {@code tryBuy} 自带这个语义）。
 * 冷却挂在条目自己的图标上（宿主 {@code tryBuy} 先查这件物品的购买冷却），
 * 于是 180 秒冷却期间她既买不成、也不会白花钱。</p>
 *
 * <h3>「虚假物品」</h3>
 * <p>卖出去的就是<b>真物品</b>（消防斧 / 望远镜 / 存折），只是多挂一条
 * {@link ModDataComponents#FAKE_ITEM} 组件：可用的判定、到期时刻、归属全在里面。
 * 扫地僧式的清扫每 4 刻跑一次，覆盖"在她背包里到期"、"到了别人背包里（＝被交换）"、
 * "掉在地上到期"、"摆在打开的容器里"四种情况；她本人在尸体里的那一份由
 * {@code HoushouMargoRole#onDeathWithBody} 立刻抹掉。</p>
 */
public final class HoushouMargoLogic {

    /** 【模仿·伪声】第一条音效：左轮手枪射击。 */
    public static final ResourceLocation VOICE_REVOLVER_ID = id("houshou_margo_voice_revolver");
    /** 【模仿·伪声】第二条音效：停电。 */
    public static final ResourceLocation VOICE_BLACKOUT_ID = id("houshou_margo_voice_blackout");
    /** 【模仿·伪声】第三条音效（第 174 项，用户 9/30）：药剂师酿药。 */
    public static final ResourceLocation VOICE_BREW_ID = id("houshou_margo_voice_brew");

    /** 商店里三件「虚假物品」的显示名（第 100 项：名字明写"虚假…"，外观仍是真货）。 */
    public static final String FAKE_FIRE_AXE_KEY = "item.mozzarella.houshou_margo.fake_fire_axe";
    public static final String FAKE_SPYGLASS_KEY = "item.mozzarella.houshou_margo.fake_spyglass";
    public static final String FAKE_PASSBOOK_KEY = "item.mozzarella.houshou_margo.fake_passbook";

    /** 清扫间隔（刻）。第 176 项（用户 9/30）：改成**每刻**——"跑到别人手里就立刻没"这件事不能拖 0.2 秒。 */
    private static final int SWEEP_INTERVAL = 1;

    /** 尸体里的赝品清扫间隔（刻）：一具尸体要翻整个尸袋，没必要每刻来。 */
    private static final int CORPSE_SWEEP_INTERVAL = 10;

    /** 「痕迹」的职业体检间隔（刻）：每 2 秒看一次主人还是不是宝生玛格。 */
    private static final int TRACE_CHECK_INTERVAL = 40;

    /** 待补扫的尸体（{@link #scheduleCorpsePurge}）：卡片入殓与遗体入袋可能有先后。 */
    private static final List<PendingCorpsePurge> PENDING_PURGES = new ArrayList<>();

    /** 尸体补扫的宽限（刻）——超过这么久还没找到遗体就丢掉这条待办。 */
    private static final int PURGE_GRACE_TICKS = 40;

    private record PendingCorpsePurge(ServerLevel level, int bodyEntityId, int dueTick) {
    }

    private HoushouMargoLogic() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, path);
    }

    /** 这名玩家是不是宝生玛格（服务端判定用）。 */
    public static boolean isRole(Player player) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        return HoushouMargoRole.isHoushouMargo(
                io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(level).getRole(player));
    }

    // ==================== 注册 ====================

    public static void register(SRERole margoRole) {
        // 1) 【模仿·伪声】：三条音效 = 三个技能定义 → 切换键轮换、技能键释放
        RoleSkill.register(margoRole,
                RoleSkill.skill(VOICE_REVOLVER_ID, "skill.mozzarella.houshou_margo.voice_revolver",
                        ctx -> playVoice(ctx, TMMSounds.ITEM_REVOLVER_SHOOT))
                        .cooldownTicks(0)
                        .customAnnounce(HoushouMargoLogic::applyVoiceCooldown)
                        .showOnHud(true)
                        .build(),
                RoleSkill.skill(VOICE_BLACKOUT_ID, "skill.mozzarella.houshou_margo.voice_blackout",
                        // 第 177 项（用户 9/30）：停电这一声要**同时**带上"灯闸"那一下
                        // 第 222 项（用户 10/1）：改成在**每个听众自己脚下**播、只他自己听得到——
                        // 原来按"以玛格为原点"广播时，多名听众各自收到同一位置的衰减音，
                        // 叠在一起既吵又判断不出方向。
                        ctx -> playVoiceAtListener(ctx,
                                TMMSounds.AMBIENT_BLACKOUT, TMMSounds.BLOCK_LIGHT_TOGGLE))
                        .cooldownTicks(0)
                        .customAnnounce(HoushouMargoLogic::applyVoiceCooldown)
                        .showOnHud(true)
                        .build(),
                // 第 174 项（用户 9/30）：第三条——药剂师那一声；
                // 第 204 项（用户 10/1）：音效换成 noellesroles.syringe_stab（宿主药剂师扎针那声）
                RoleSkill.skill(VOICE_BREW_ID, "skill.mozzarella.houshou_margo.voice_brew",
                        ctx -> playVoice(ctx, org.agmas.noellesroles.init.NRSounds.SYRINGE_STAB))
                        .cooldownTicks(0)
                        .customAnnounce(HoushouMargoLogic::applyVoiceCooldown)
                        .showOnHud(true)
                        .build());

        // 2) 拿到职业：魔力填满（开局 2 点）
        ModdedRoleAssigned.EVENT.register((player, assigned) -> {
            if (!HoushouMargoRole.isHoushouMargo(assigned)) {
                return;
            }
            HoushouMargoData data = HoushouMargoData.of(player);
            if (data != null) {
                data.reset();
            }
        });

        // 3) 「虚假物品」用不了：右键、左键打人、左键砍方块三条路全都吃掉
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.has(ModDataComponents.FAKE_ITEM)) {
                return InteractionResultHolder.fail(stack);
            }
            return InteractionResultHolder.pass(stack);
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
                player.getItemInHand(hand).has(ModDataComponents.FAKE_ITEM)
                        ? InteractionResult.FAIL
                        : InteractionResult.PASS);
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                player.getItemInHand(hand).has(ModDataComponents.FAKE_ITEM)
                        ? InteractionResult.FAIL
                        : InteractionResult.PASS);

        // 4) 每刻：回魔力；每 4 刻：清扫「虚假物品」；顺手补扫尸体
        ServerTickEvents.END_SERVER_TICK.register(HoushouMargoLogic::tick);

        // 5) 开局清掉上一局的残留（魔力本身随职业数据走，这里只管待办队列）
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> reset());
    }

    // ==================== 【模仿·伪声】 ====================

    /**
     * 这一次施法要挂多长冷却（tick）：<b>只有"魔力不足"时才有值</b>，成功释放时为 0。
     *
     * <p>为什么要绕这一道：宿主的 {@code RoleSkill#useUnified} 在 handler 返回 false 时
     * <b>直接 return</b>，既不走 {@code markSkillUsed} 也不走 announce 回调；
     * 而 HUD 读的技能状态（{@code SkillState#cooldown}）是在那条路上被镜像与同步的。
     * 于是 alpha.27 在 handler 里写的冷却会被"就绪"盖过去（用户实测：技能栏仍显示就绪）。
     * 现在改成：魔力不足也返回 true，让宿主走完那条路，再由 announce 回调把冷却写进去
     * （这条正是 {@link com.mozzarella.skill.SkillCooldowns} 采用的、被其它职业验证过的写法）。</p>
     */
    private static final Map<UUID, Integer> VOICE_COOLDOWN = new HashMap<>();

    /** 冷却重发队列：玩家 → {冷却刻数, 还要重发几次}（见 {@link #tickVoiceCooldownResend}）。 */
    private static final Map<UUID, int[]> VOICE_COOLDOWN_RESEND = new HashMap<>();

    /** 冷却重发次数：5 刻足够把状态推到客户端，又不会把冷却拖长（0.25 秒）。 */
    private static final int VOICE_COOLDOWN_RESEND_TIMES = 5;

    /**
     * 【模仿·伪声】的冷却写在<b>两条音效上</b>：魔力是共用的，所以"魔力不足"时两条都应该显示冷却，
     * 否则按切换键换一条音效就能看到"就绪"，与"无法发动【模仿】"矛盾。
     */
    private static void setVoiceCooldown(ServerPlayer player, int ticks) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        ability.setSkillCooldown(VOICE_REVOLVER_ID, ticks);
        ability.setSkillCooldown(VOICE_BLACKOUT_ID, ticks);
        ability.setSkillCooldown(VOICE_BREW_ID, ticks); // 第 174 项：第三条音效一起吃这份冷却
    }

    /**
     * 施法后的冷却落地（announce 回调，运行在 {@code markSkillUsed} 之后）。
     *
     * <p>两条来源都会先塞进 {@link #VOICE_COOLDOWN}：①魔力不足（放不出）；②这一下把魔力花到 0
     * （下一段模仿同样放不出）。没塞值就是"还有魔力"，把冷却清零。</p>
     */
    private static void applyVoiceCooldown(RoleSkill.AnnounceInfo.AnnounceContext actx) {
        Integer pending = VOICE_COOLDOWN.remove(actx.player().getUUID());
        int ticks = pending == null ? 0 : Math.max(20, pending);
        setVoiceCooldown(actx.player(), ticks);
    }

    /**
     * 放一段"别人的声音"：在自己的位置、只发给半径内的玩家。
     *
     * @return 恒为 true：失败（魔力不足）时也要让宿主走完"标记已使用 + announce"那条路，
     *         我们才能把冷却写进技能状态（见 {@link #VOICE_COOLDOWN}）
     */
    private static boolean playVoice(RoleSkill.RoleSkillContext ctx, SoundEvent... sounds) {
        return castVoice(ctx, false, sounds);
    }

    /**
     * 第 222 项（用户 10/1）：停电这类<b>环境音</b>不在玛格那儿播，而是在每个听众<b>自己脚下</b>播
     * （见 {@link #playAtListenerPosition}）：听的人只觉得"我这儿停电了"，听不到声音从哪个方向来，
     * 也不会和别人的那一声叠成噪音。
     */
    private static boolean playVoiceAtListener(RoleSkill.RoleSkillContext ctx, SoundEvent... sounds) {
        return castVoice(ctx, true, sounds);
    }

    /**
     * 施法公共流程：判定职业 → 花魔力（不够就进冷却并提示）→ 播音 → 提示 → 魔力见底则立刻进冷却。
     *
     * @param atListener true = 在每个听众自己的位置播（停电）；false = 以玛格为原点、按半径衰减（枪声 / 扎针）
     */
    private static boolean castVoice(RoleSkill.RoleSkillContext ctx, boolean atListener, SoundEvent... sounds) {
        ServerPlayer caster = ctx.player();
        if (!isRole(caster)) {
            return false;
        }
        HoushouMargoData data = HoushouMargoData.of(caster);
        if (data == null) {
            return false;
        }
        if (!data.spend(1)) {
            // 第 106 项：魔力不足 → 技能进冷却，长度 = 距离下 1 点魔力到账还有多久
            //（魔力一回来技能正好能按）；技能栏显示的正是这段冷却，而不是"就绪"。
            int cooldown = Math.max(20, data.ticksUntilNextMana());
            VOICE_COOLDOWN.put(caster.getUUID(), cooldown);
            setVoiceCooldown(caster, cooldown);            // 当场写一遍
            VOICE_COOLDOWN_RESEND.put(caster.getUUID(), new int[] { cooldown, VOICE_COOLDOWN_RESEND_TIMES });
            tip(caster, "message.mozzarella.houshou_margo.no_mana");
            return true;
        }
        if (atListener) {
            playAtListenerPosition(caster, sounds);
        } else {
            playFromOwnPosition(caster, sounds);
        }
        tip(caster, "message.mozzarella.houshou_margo.voice_cast");
        // 第 106 项（alpha.29 复核）：这一下**把最后一点魔力花掉了** → 在下一点魔力到账之前
        // 她放不出任何【模仿】，所以技能栏应该立刻变成冷却，而不是等玩家再按一次才发现。
        // 只判断"剩余魔力 ≤ 0"（而不是"花之前是 1"），2 点魔力时第一下完还剩 1 点，照旧显示就绪。
        if (data.manaOrDefault() <= 0) {
            int cooldown = Math.max(20, data.ticksUntilNextMana());
            VOICE_COOLDOWN.put(caster.getUUID(), cooldown);
            setVoiceCooldown(caster, cooldown);
            VOICE_COOLDOWN_RESEND.put(caster.getUUID(), new int[] { cooldown, VOICE_COOLDOWN_RESEND_TIMES });
        }
        return true;
    }

    /**
     * 以宝生玛格为中心向外播放，<b>只有半径内的玩家收得到，且音量随距离衰减</b>
     * （第 101 项定半径、第 173 项补衰减）。
     *
     * <p>为什么不能只调音量：{@code ServerLevel#playSound} 是按
     * {@code 音量 > 1 ? 16 × 音量 : 16} 格广播的，而左轮枪声本身是大衰减距离的那种音效，
     * 于是"发到 18 格"并不等于"只在 18 格内听得见"，也不等于"越远越轻"。
     * 这里自己按半径筛人、逐个发 {@code ClientboundSoundPacket}：包只发到圈内，
     * 且音量按 {@code 1 - 0.9 × (距离 / 半径)} 线性衰减（圈边留 10%，
     * 免得站在半径边上的人<b>一点都听不到</b>）。</p>
     *
     * @param sounds 一次施法要放的声音（第 177 项：停电会一次放两声）
     */
    private static void playFromOwnPosition(ServerPlayer caster, SoundEvent... sounds) {
        double radius = Math.max(1.0, MozzarellaConfig.get().houshouMargoMimicRadiusBlocks);
        for (ServerPlayer listener : caster.serverLevel().players()) {
            double distance = Math.sqrt(listener.distanceToSqr(caster));
            if (distance > radius || listener.connection == null) {
                continue;
            }
            float volume = (float) Math.max(0.1D, 1.0D - 0.9D * (distance / radius));
            for (SoundEvent sound : sounds) {
                listener.connection.send(new ClientboundSoundPacket(
                        Holder.direct(sound), SoundSource.PLAYERS,
                        caster.getX(), caster.getY(), caster.getZ(), volume, 1.0f,
                        listener.getRandom().nextLong()));
            }
        }
    }

    /**
     * 第 222 项（用户 10/1）：把声音发到<b>每个听众自己的坐标</b>上——同一个人收到的那份，
     * 声源就是他站的位置，于是听起来"就在自己身上/脚下"，判断不出方向，也不会因为大家
     * 都听到同一个远处的声源而叠成噪音。
     *
     * <p>做法与 {@link #playFromOwnPosition} 同源：仍是按半径筛人 + 只给圈内的人发包，
     * 只是坐标换成收件人自己的、音量恒为 1.0（不需要距离衰减）。</p>
     */
    private static void playAtListenerPosition(ServerPlayer caster, SoundEvent... sounds) {
        double radius = Math.max(1.0, MozzarellaConfig.get().houshouMargoMimicRadiusBlocks);
        for (ServerPlayer listener : caster.serverLevel().players()) {
            if (listener.connection == null || Math.sqrt(listener.distanceToSqr(caster)) > radius) {
                continue;
            }
            for (SoundEvent sound : sounds) {
                listener.connection.send(new ClientboundSoundPacket(
                        Holder.direct(sound), SoundSource.PLAYERS,
                        listener.getX(), listener.getY(), listener.getZ(), 1.0f, 1.0f,
                        listener.getRandom().nextLong()));
            }
        }
    }

    // ==================== 商店 ====================
    /** 宝生玛格的商店：一件【模仿·痕迹】+ 三件「虚假物品」。 */
    public static List<ShopEntry> shopEntries() {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<ShopEntry> entries = new ArrayList<>(4);

        if (cfg.houshouMargoTracePrice > 0) {
            // 图标用用户抠好的「玛格·痕迹模仿改良」（我们自己的 trace_marker 物品）
            ItemStack icon = named(com.mozzarella.item.ModItems.TRACE_MARKER,
                    HoushouMargoRole.TRACE_SHOP_NAME_KEY);
            entries.add(ModShopEntries.instantAction(icon, cfg.houshouMargoTracePrice,
                    ShopEntry.Type.TOOL, HoushouMargoLogic::spawnTrace,
                    cfg.houshouMargoTraceCooldownSeconds));
        }
        if (cfg.houshouMargoFakeItemPrice > 0) {
            // 第 100 项：商店里这三件的名字明写「虚假…」（ITEM_NAME 写在商店那一份栈上，
            // 买走的副本连名字一起带走，所以背包里也显示"虚假消防斧"）。
            entries.add(fakeItemEntry(named(ModItems.FIRE_AXE, FAKE_FIRE_AXE_KEY)));
            // 第 99 项：望远镜要原版 MC 的那只（Items.SPYGLASS），不是宿主的倍镜（TMMItems.SCOPE）
            entries.add(fakeItemEntry(named(Items.SPYGLASS, FAKE_SPYGLASS_KEY)));
            entries.add(fakeItemEntry(named(ModItems.PASSBOOK, FAKE_PASSBOOK_KEY)));
        }
        return entries;
    }

    /** 给商店那一份栈起个"虚假…"的显示名（{@code ITEM_NAME}：只改默认名，不带斜体）。 */
    private static ItemStack named(Item item, String nameKey) {
        ItemStack stack = item.getDefaultInstance();
        stack.set(DataComponents.ITEM_NAME, Component.translatable(nameKey));
        return stack;
    }

    /**
     * 一件「虚假物品」：本体就是真物品，买下时给它挂上
     * {@link ModDataComponents#FAKE_ITEM}（归属 + 到期时刻），所以买两次拿到的是两件独立的赝品。
     */
    private static ShopEntry fakeItemEntry(ItemStack shown) {
        int price = MozzarellaConfig.get().houshouMargoFakeItemPrice;
        return new ShopEntry(shown, price, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(Player player) {
                ItemStack copy = shown.copy();
                long expire = player.level().getGameTime()
                        + Math.max(1, MozzarellaConfig.get().houshouMargoFakeItemLifetimeSeconds) * 20L;
                copy.set(ModDataComponents.FAKE_ITEM, new FakeItem(player.getUUID(), expire));
                return RoleUtils.insertStackInFreeSlot(player, copy);
            }
        };
    }

    // ==================== 【模仿·痕迹】 ====================

    /**
     * 买下【模仿·痕迹】：原地留下一具只有她看得见的假玩家。
     *
     * @return true = 购买成立（扣钱；冷却由商店条目自己挂上）；false = 不成立、钱不扣
     */
    private static boolean spawnTrace(Player buyer) {
        if (!(buyer instanceof ServerPlayer margo) || !isRole(margo)) {
            return false;
        }
        HoushouMargoData data = HoushouMargoData.of(margo);
        if (data == null) {
            return false;
        }
        if (!data.spend(1)) {
            tip(margo, "message.mozzarella.houshou_margo.no_mana");
            return false;
        }
        ServerLevel level = margo.serverLevel();
        FakerDummyEntity trace = ModEntities.FAKER_DUMMY.create(level);
        if (trace == null) {
            // 造不出来就把魔力还回去，别让她白花一点
            data.add(1);
            return false;
        }
        trace.moveTo(margo.getX(), margo.getY(), margo.getZ(), margo.getYRot(), 0.0F);
        // 皮肤用她自己的：这具"痕迹"本来就是她的影子（而且只有她看得见）
        trace.initialize(margo, margo, FakerDummyEntity.HELD_EMPTY);
        trace.makeTrace(margo.getUUID(),
                Math.max(1, MozzarellaConfig.get().houshouMargoTraceLifetimeSeconds) * 20);
        trace.setYHeadRot(margo.getYRot());
        level.addFreshEntity(trace);
        tip(margo, "message.mozzarella.houshou_margo.trace_spawned");
        return true;
    }

    // ==================== 每刻 ====================

    private static void tick(MinecraftServer server) {
        tickVoiceCooldownResend(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            HoushouMargoData data = HoushouMargoData.of(player);
            if (data != null) {
                data.tickRegen();
            }
        }
        if (server.getTickCount() % SWEEP_INTERVAL == 0) {
            sweepFakeItems(server);
        }
        // 第 176 项：尸体（别人的尸袋）里也会被塞进赝品——按 0.5 秒扫一次即可
        if (server.getTickCount() % CORPSE_SWEEP_INTERVAL == 0) {
            sweepFakeItemsInBodies(server);
        }
        // 第 110 项（alpha.30）：主人换了职业（被交换、被转化……）→ 收回他的「痕迹」
        if (server.getTickCount() % TRACE_CHECK_INTERVAL == 0) {
            sweepLostRoleTraces(server);
        }
        tickCorpsePurges(server);
    }

    /**
     * 第 176 项（用户 9/30）：把「虚假物品」从**别人的尸袋**里也清掉。
     *
     * <p>「被交换」之后赝品可能落在对方的背包里；对方一死，那些东西会随他的背包搬进遗体，
     * 而遗体容器在服务端是能直接翻的（我们自己的 {@code purgeBody} 早就这么做了，
     * 只是此前只在<b>她本人</b>死亡时清她自己的那份）。</p>
     */
    private static void sweepFakeItemsInBodies(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (PlayerBodyEntity body : level.getEntities(
                    io.wifi.starrailexpress.index.TMMEntities.PLAYER_BODY, b -> true)) {
                purgeBody(body);
            }
        }
    }

    /**
     * 体检：主人已经<b>不再是宝生玛格</b>的「痕迹」一律收回。
     *
     * <p>客户端那边也会相应不再给它画本体与轮廓，但世界里的实体得由服务端清掉才算干净
     * （否则它会一直站到寿命结束）。每 2 秒扫一次，痕迹数量本来就只有个位数。</p>
     */
    private static void sweepLostRoleTraces(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (FakerDummyEntity trace : level.getEntities(ModEntities.FAKER_DUMMY,
                    d -> d.isTrace())) {
                UUID ownerId = trace.getTraceOwner();
                if (ownerId == null) {
                    continue;
                }
                ServerPlayer owner = server.getPlayerList().getPlayer(ownerId);
                if (owner == null) {
                    continue; // 掉线：实体自己会收
                }
                // 第 111 项：死亡（旁观）/ 创造模式不算"换职业"，那时痕迹照旧留着
                boolean roleMatters = owner.isAlive() && !owner.isSpectator() && !owner.isCreative();
                if (roleMatters && !isRole(owner)) {
                    trace.discard();
                }
            }
        }
    }

    /**
     * 冷却重发：施法失败后的几刻里把同一条冷却再写几遍。
     *
     * <p>为什么需要这个兜底：那条冷却是在"处理技能包"的过程中写进 CCA 的，
     * 用户实测这一条路没能在技能栏上显示出来（第 106 项第一次修复失败）。
     * 与其继续猜宿主内部哪一步把它吞掉，不如在随后的几刻里再写几遍——
     * 每次写入都会 {@code sync()}，客户端一定收得到；代价只有把冷却拖长 0.25 秒。</p>
     */
    private static void tickVoiceCooldownResend(MinecraftServer server) {
        if (VOICE_COOLDOWN_RESEND.isEmpty()) {
            return;
        }
        var iterator = VOICE_COOLDOWN_RESEND.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            int[] value = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || value[1] <= 0) {
                iterator.remove();
                continue;
            }
            setVoiceCooldown(player, value[0]);
            value[1]--;
        }
    }

    /**
     * 清扫「虚假物品」：到她手的都留着，跑到别处 / 到点的一律抹掉。
     *
     * <p><b>为什么是"找得到就抹、而不是挂个倒计时</b>"：这张组件挂在栈上，
     * 而栈会被搬来搬去（拾取、掉落、开箱、进尸袋），没有哪一处能保证回调到我们。
     * 与其到处挂钩子，不如按"它现在在哪儿"来判：在她背包里 → 只有到期才没；
     * 在别人背包里 → 就是投稿表说的"被交换"，立刻没；掉在地上 → 到期没；
     * 摆在打开的容器里 → 到期没（不是她本人的容器则立刻没）。</p>
     *
     * <p>第 176 项（用户 9/30）：口径是"存在于其他玩家背包中、容器中等时<b>立刻</b>消失"，
     * 所以这一轮把清扫改成<b>每刻</b>跑、并把覆盖面补到末影箱与别人的尸袋
     * （见 {@link #sweepFakeItemsInBodies}）——原来每 4 刻才扫一次，留了 0.2 秒的空档。</p>
     */
    private static void sweepFakeItems(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerPlayer holder : server.getPlayerList().getPlayers()) {
            sweepContainer(holder, holder.getInventory(), now);
            // 第 176 项：末影箱也算"容器"——它也是服务端够得着的、能被塞赝品的地方
            sweepContainer(holder, holder.getEnderChestInventory(), now);
            sweepOpenMenu(holder, now);
        }
        for (ServerLevel level : server.getAllLevels()) {
            for (ItemEntity item : level.getEntities(EntityType.ITEM,
                    e -> e.getItem().has(ModDataComponents.FAKE_ITEM))) {
                FakeItem tag = item.getItem().get(ModDataComponents.FAKE_ITEM);
                if (tag != null && tag.expireTick() <= now) {
                    item.discard();
                }
            }
        }
    }

    private static void sweepContainer(ServerPlayer holder, Container container, long now) {
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            FakeItem tag = stack.get(ModDataComponents.FAKE_ITEM);
            if (tag == null) {
                continue;
            }
            // 到了别人手上 = 被交换 → 立刻消失；过期 → 消失
            boolean foreign = !tag.owner().equals(holder.getUUID());
            if (foreign || tag.expireTick() <= now) {
                container.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    /**
     * 玩家正开着的那个容器（箱子 / 尸袋……）也扫一遍。
     *
     * <p>关闭的容器我们够不着，但"把赝品塞进箱子"这个动作必须开着箱子才做得出来，
     * 所以这一条足以堵住"把 10 秒的赝品藏起来慢慢用"这条路。</p>
     */
    private static void sweepOpenMenu(ServerPlayer holder, long now) {
        AbstractContainerMenu menu = holder.containerMenu;
        if (menu == null || menu == holder.inventoryMenu) {
            return;
        }
        for (Slot slot : menu.slots) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                continue;
            }
            FakeItem tag = stack.get(ModDataComponents.FAKE_ITEM);
            if (tag == null) {
                continue;
            }
            // 界面下半截是她自己的背包格（上面那条已经判过），这里连同箱子格子一起按同一口径处理：
            // 不是她的 → 立刻没；到点了 → 没。
            boolean foreign = !tag.owner().equals(holder.getUUID());
            if (foreign || tag.expireTick() <= now) {
                slot.set(ItemStack.EMPTY);
            }
        }
    }

    // ==================== 尸体里的赝品 ====================

    /**
     * 她倒下时把遗体里的「虚假物品」抹掉。
     *
     * <p>立刻清一次，再排一次"下一刻再清"：{@code onDeathWithBody} 触发时
     * 背包可能还没搬进遗体（顺序由宿主决定），补扫一次最保险。</p>
     */
    public static void scheduleCorpsePurge(PlayerBodyEntity body) {
        if (body == null || body.isRemoved()) {
            return;
        }
        purgeBody(body);
        if (body.level() instanceof ServerLevel level && level.getServer() != null) {
            PENDING_PURGES.add(new PendingCorpsePurge(level, body.getId(),
                    level.getServer().getTickCount() + 1));
        }
    }

    private static void tickCorpsePurges(MinecraftServer server) {
        if (PENDING_PURGES.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        PENDING_PURGES.removeIf(pending -> {
            if (now - pending.dueTick() > PURGE_GRACE_TICKS) {
                return true;
            }
            var entity = pending.level().getEntity(pending.bodyEntityId());
            if (entity instanceof PlayerBodyEntity body) {
                purgeBody(body);
                return true;
            }
            return false;
        });
    }

    private static void purgeBody(PlayerBodyEntity body) {
        if (body == null || body.isRemoved()) {
            return;
        }
        PlayerBodyEntityContainer container = PlayerBodyEntityComponent.KEY.get(body).getCorpseInventory();
        if (container == null) {
            return;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).has(ModDataComponents.FAKE_ITEM)) {
                container.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    public static void reset() {
        PENDING_PURGES.clear();
        VOICE_COOLDOWN.clear();
        VOICE_COOLDOWN_RESEND.clear();
    }

    // ==================== 小工具 ====================

    /** 动作栏提示（只有本人看得到）。 */
    private static void tip(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }
}
