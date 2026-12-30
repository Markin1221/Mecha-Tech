package com.markin.mechatech.block.entity;

import com.markin.mechatech.block.MachineBlock;
import com.markin.mechatech.component.ModComponents;
import com.markin.mechatech.entity.MechaEntity;
import com.markin.mechatech.exo.ExoArmorItem;
import com.markin.mechatech.items.EnergyCellItem;
import com.markin.mechatech.mecha.MechaData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Estação de Recarga: sem tela. Carrega e conserta mechas até 6 blocos; carrega exo-armadura e células de quem chega perto. */
public class RechargeStationBlockEntity extends MachineBlockEntity {
	private static final int MECHA_CHARGE = 4000, ITEM_CHARGE = 1000, REPAIR_COST = 150;

	public RechargeStationBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.RECHARGE_STATION, pos, state, 0, 64000, 1024, 0);
	}

	public static void tick(Level level, BlockPos pos, BlockState state, RechargeStationBlockEntity be) {
		if (level.getGameTime() % 10 != 0) return;
		ServerLevel sl = (ServerLevel) level;
		boolean working = false;
		for (MechaEntity m : level.getEntitiesOfClass(MechaEntity.class, new AABB(pos).inflate(6))) {
			MechaData d = m.data();
			int add = be.take(Math.min(MECHA_CHARGE, d.maxEnergy() - m.energy()));
			if (add > 0) m.setEnergy(m.energy() + add);
			boolean fix = (d.worn() || m.getHealth() < m.getMaxHealth()) && be.take(REPAIR_COST) > 0;
			if (fix) m.repair(1, 2f);
			if (add > 0 || fix) {
				working = true;
				sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + d.height() * 0.5, m.getZ(), 6, 0.5, d.height() * 0.25, 0.5, 0.1);
			}
		}
		for (Player p : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(3))) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack s = p.getInventory().getItem(i);
				int max = ExoArmorItem.isExo(s) ? ExoArmorItem.MAX_ENERGY : s.getItem() instanceof EnergyCellItem ? EnergyCellItem.MAX : 0;
				if (max == 0) continue;
				int now = s.getOrDefault(ModComponents.EXO_ENERGY, 0), add = be.take(Math.min(ITEM_CHARGE, max - now));
				if (add <= 0) continue;
				s.set(ModComponents.EXO_ENERGY, now + add);
				working = true;
			}
		}
		if (state.getValue(MachineBlock.LIT) != working) level.setBlock(pos, state.setValue(MachineBlock.LIT, working), 3);
	}

	/** Tira até "want" da bateria; devolve quanto saiu. */
	private int take(int want) {
		int n = (int) Math.max(0, Math.min(want, energy.amount));
		if (n > 0) {
			energy.amount -= n;
			setChanged();
		}
		return n;
	}
}
