package com.markin.mechatech.entity;

import com.markin.mechatech.mecha.MechaData;

/** Entidade desenhada com as peças de mecha (jogador ou inimigo). */
public interface MechaLike {
	MechaData data();
	MechaAnim anim();
	default int shield() { return 0; }
	/** Luzes acesas em vermelho (Overdrive, fúria de chefe, pavio do Rastejador). */
	default boolean overdrive() { return false; }
}
