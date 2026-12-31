package com.markin.mechatech.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import com.markin.mechatech.MechaTech;

import com.markin.mechatech.entity.MechaLike;
import com.markin.mechatech.entity.MechaRig;
import com.markin.mechatech.mecha.MechaLayout;

import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.Map;

/** O .geo.json só tem os bones: as peças são penduradas neles, então qualquer combinação e pintura funciona. */
final class MechaGeoModel<T extends GeoAnimatable> extends GeoModel<T> {
	private static final Map<MechaLayout.Frame, Identifier> IDS = new EnumMap<>(MechaLayout.Frame.class);
	private static final Identifier TEXTURE = MechaTech.id("textures/entity/fx/white.png");

	@Override public Identifier getModelResource(GeoRenderState state) { return id(((MechaEntityRenderer.State) state).parts.layout); }
	@Override public Identifier getTextureResource(GeoRenderState state) { return TEXTURE; }
	@Override public Identifier getAnimationResource(T animatable) { return id(((MechaLike) animatable).layout()); }

	private static Identifier id(MechaLayout l) { return IDS.computeIfAbsent(l.frame, f -> MechaTech.id("entity/mecha_" + MechaRig.gait(l).model())); }
}
