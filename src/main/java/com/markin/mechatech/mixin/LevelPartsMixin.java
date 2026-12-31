package com.markin.mechatech.mixin;

import com.markin.mechatech.colossal.ColossalPart;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Mira, projéteis e explosões acham as partes do colossal pela caixa inteira (o jogo faz o mesmo com as partes do dragão). */
@Mixin(Level.class)
public abstract class LevelPartsMixin implements ColossalPart.Holder {
	@Unique private final List<ColossalPart> mechatech$list = new ArrayList<>();

	@Override public List<ColossalPart> mechatech$parts() { return mechatech$list; }

	@Inject(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;", at = @At("RETURN"))
	private void mechatech$colossal(Entity except, AABB box, Predicate<? super Entity> filter, CallbackInfoReturnable<List<Entity>> cir) {
		if (mechatech$list.isEmpty()) return;
		mechatech$list.removeIf(Entity::isRemoved);
		for (ColossalPart p : mechatech$list) {
			if (p != except && p.getBoundingBox().intersects(box) && filter.test(p) && !cir.getReturnValue().contains(p)) cir.getReturnValue().add(p);
		}
	}
}
