package com.markin.mechatech.client.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** O shader de item não tem flash de dano; com as camadas dá pra redesenhar a peça com o shader de entidade. */
@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {
	@Accessor("layers")
	ItemStackRenderState.LayerRenderState[] mechatech$layers();

	@Accessor("activeLayerCount")
	int mechatech$count();
}
