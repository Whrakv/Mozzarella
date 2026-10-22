package com.mozzarella.entity;

import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRules;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import io.wifi.starrailexpress.content.entity.GrenadeEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A single thrown staff form owns its order snapshot until the whole explosion is settled. */
public final class RienGrenadeEntity extends GrenadeEntity {
    public static EntityType<RienGrenadeEntity> TYPE;
    private RienLogic.AttackBatch batch;
    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, RienLogic.id("rien_grenade"),
                EntityType.Builder.<RienGrenadeEntity>of(RienGrenadeEntity::new, MobCategory.MISC)
                        .sized(.25f, .25f).clientTrackingRange(8).updateInterval(1).build("mozzarella:rien_grenade"));
    }
    public RienGrenadeEntity(EntityType<? extends RienGrenadeEntity> type, Level level) { super(type, level); }
    public RienGrenadeEntity(ServerLevel level, ServerPlayer owner, RienLogic.AttackBatch batch) {
        this(TYPE, level); setOwner(owner); this.batch = batch;
        setPos(owner.getX(), owner.getEyeY() - .15, owner.getZ());
    }
    @Override protected Item getDefaultItem() { return io.wifi.starrailexpress.index.TMMItems.GRENADE; }
    @Override protected void onHit(HitResult result) {
        if (level().isClientSide) { super.onHit(result); return; }
        if (getOwner() instanceof ServerPlayer owner && RienLogic.validBatch(owner, batch)) {
            RienLogic.resolveNative(owner, batch, () -> {
                // Native grenade immunity may skip killPlayer entirely (e.g. protected Meatball).
                for (double offset : new double[]{0, .5, -.5, 1, -1})
                    for (var affected : GrenadeEntity.getPlayersAffectedByExplosion(level(), getX(), getY() + offset, getZ(), 4))
                        if (affected instanceof net.minecraft.world.entity.player.Player target)
                            RienLogic.recordNativeAttempt(target, owner);
                super.onHit(result);
            });
            RienLogic.finish(owner, batch);
        }
        discard();
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide || isRemoved()) return;
        if (!(getOwner() instanceof ServerPlayer owner) || !RienLogic.validBatch(owner, batch)) { discard(); return; }
        if (tickCount >= 100) { RienLogic.finish(owner, batch); discard(); }
    }
}
