package com.markin.mechatech.entity;

import com.geckolib.animatable.GeoEntity;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaLayout;

/** Entidade desenhada com as peças de mecha (jogador ou inimigo). */
public interface MechaLike extends GeoEntity {
	MechaData data();
	MechaAnim anim();
	MechaLayout layout();
	default int shield() { return 0; }
	/** Luzes acesas em vermelho (Overdrive, fúria de chefe, pavio do Rastejador). */
	default boolean overdrive() { return false; }
}
