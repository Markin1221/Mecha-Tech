package com.markin.mechatech.entity;

import com.markin.mechatech.mecha.MechaData;

/** Entidade desenhada com as peças de mecha (jogador ou inimigo). */
public interface MechaLike {
	MechaData data();
	MechaAnim anim();
	default int shield() { return 0; }
}
