package com.overpoweredmobs;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;

public class EndermanAggroGoal extends NearestAttackableTargetGoal<Player> {
    public EndermanAggroGoal(Monster enderman) {
        // Vanilla combat targeting respects follow range, visibility, and player game mode.
        super(enderman, Player.class, 10, true, false,
            (target, level) -> !enderman.hasIndirectPassenger(target));
    }

    @Override
    public boolean canUse() {
        return OverpoweredMobs.getConfig().isEnableAngryEndermen()
            && !((NeutralMob) mob).isAngry() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        // Read the current config so /opm reload also updates existing Endermen.
        return OverpoweredMobs.getConfig().isEnableAngryEndermen() && target != null
            && target.level() == mob.level() && super.canContinueToUse();
    }

    public boolean owns(LivingEntity current) {
        return target != null && target == current;
    }

    @Override
    public void stop() {
        super.stop();
        target = null;
    }
}
