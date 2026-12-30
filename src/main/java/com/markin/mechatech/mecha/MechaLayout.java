package com.markin.mechatech.mecha;

/**
 * Esqueleto do mecha: a perna escolhida define o corpo (humanoide, joelho invertido, fera, aranha, tanque ou drone).
 * Medidas em blocos, origem = chão, frente = -Z. Usado pelo desenho (cliente) e por colisão, mira e câmera (servidor).
 */
public final class MechaLayout {
	public enum Frame {
		//      coxa canela cintura torsoZ inclinação ombro  largura/altura
		HUMANOID(9, 10.5f, 1.5f, 0, 0, 0, 0.48f),
		RAPTOR(10, 13, 1.5f, 0.5f, 9, 0, 0.5f),
		BEAST(10, 12, 0.5f, -7, 52, 34, 0.85f),
		SPIDER(11, 18, 3, -1, 4, 0, 0.8f),
		TANK(0, 0, 3.6f, -0.4f, 0, 0, 0.62f),
		DRONE(0, 0, 0, 0, 14, 12, 0.6f);

		/** Pescoço esticado da fera, pra cabeça não sumir entre os ombros. */
		public float headOut, headUp;

		static {
			BEAST.headOut = 4.5f;
			BEAST.headUp = 1.5f;
		}

		public final float thigh, shin, waist, torsoZ, pitch, shoulder, width;

		Frame(float thigh, float shin, float waist, float torsoZ, float pitch, float shoulder, float width) {
			this.thigh = thigh;
			this.shin = shin;
			this.waist = waist;
			this.torsoZ = torsoZ;
			this.pitch = pitch;
			this.shoulder = shoulder;
			this.width = width;
		}

		static Frame of(MechaData d) {
			if (!MechaData.present(d.legs())) return MechaData.present(d.torso()) ? DRONE : HUMANOID;
			return switch (d.legs().variant()) {
				case "jumper_legs" -> RAPTOR;
				case "beast_legs" -> BEAST;
				case "quad_legs" -> SPIDER;
				case "tread_legs" -> TANK;
				default -> HUMANOID;
			};
		}
	}

	/** Uma perna: encaixe no corpo, giro, fase do passo e ângulos parada (coxa e joelho). */
	public record Leg(float x, float y, float z, float yaw, float phase, float thigh, float knee, String shin) { }

	private static final float PI = (float) Math.PI;
	private static final Leg[][] LEGS = {
		{new Leg(-3.4f, 0, 0, 0, 0, 6, -8, "_low"), new Leg(3.4f, 0, 0, 0, PI, 6, -8, "_low")},
		{new Leg(-4, 0, 0, 0, 0, -34, 52, "_low"), new Leg(4, 0, 0, 0, PI, -34, 52, "_low")},
		{new Leg(-5.4f, 0, -9, 0, 0, -28, 44, "_low"), new Leg(5.4f, 0, -9, 0, PI, -28, 44, "_low"),
			new Leg(-5, 0, 11, 0, PI, 30, -52, "_low2"), new Leg(5, 0, 11, 0, 0, 30, -52, "_low2")},
		{spider(35, 0), spider(90, PI), spider(145, 0), spider(-35, PI), spider(-90, 0), spider(-145, PI)},
		{}, {}
	};

	private static Leg spider(float yaw, float phase) {
		double r = Math.toRadians(yaw);
		return new Leg(-6 * (float) Math.sin(r), 0, -6 * (float) Math.cos(r), yaw, phase, 118, -110, "_low");
	}

	/** Tamanho (em blocos) de um cubo de 16 px do modelo a 100%. */
	public static final float UNIT = MechaData.BASE_HEIGHT / 2.6f;
	private static final float PX = 1 / 16f;

	public final Frame frame;
	/** Tamanho do cubo de 16 px de cada peça. */
	public final float legs, torso, head, armL, armR, pack;
	/** Alturas e posições já prontas: quadril, cintura, ombro, pescoço, olhos, mochila; topo e largura do mecha. */
	public final float hipY, torsoBottom, torsoZ, torsoTop, armY_L, eyeY, eyeZ, packY, packZ, height, width;

	public MechaLayout(MechaData d) {
		frame = Frame.of(d);
		legs = UNIT * scale(d.legs());
		torso = UNIT * scale(d.torso());
		head = UNIT * scale(d.head());
		armL = UNIT * scale(d.armLeft());
		armR = UNIT * scale(d.armRight());
		pack = UNIT * scale(d.backpack());

		float h = 0;
		for (Leg l : legs()) h = Math.max(h, reach(l.thigh, l.knee));
		hipY = frame == Frame.TANK ? 8 * PX * legs : frame == Frame.DRONE ? 5 * PX * torso : h;
		torsoBottom = hipY + frame.waist * PX * legs;
		torsoZ = frame.torsoZ * PX * legs;
		float sin = (float) Math.sin(Math.toRadians(frame.pitch)), cos = (float) Math.cos(Math.toRadians(frame.pitch)), t = PX * torso;
		torsoTop = torsoBottom + (13 * cos + frame.headUp) * t;
		armY_L = torsoBottom + 11 * cos * t;
		eyeY = torsoTop + 3.8f * PX * head;
		eyeZ = torsoZ - (13 * sin + frame.headOut) * t - 2 * PX * head;
		packY = torsoBottom + (8.5f * cos + 4 * sin) * t;
		packZ = torsoZ + (4 * cos - 8.5f * sin) * t;
		height = torsoTop + 6.5f * PX * head;
		width = height * frame.width;
	}

	private static float scale(MechaPartData p) {
		return MechaData.present(p) ? p.scale() / 100f : 1f;
	}

	public Leg[] legs() {
		return LEGS[frame.ordinal()];
	}

	/** Distância vertical do encaixe até a sola com esses ângulos (graus). */
	public float reach(float thigh, float knee) {
		return (float) (frame.thigh * Math.cos(Math.toRadians(thigh)) + frame.shin * Math.cos(Math.toRadians(thigh + knee))) * PX * legs;
	}
}
