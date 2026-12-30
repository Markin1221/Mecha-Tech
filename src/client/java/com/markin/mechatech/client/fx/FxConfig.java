package com.markin.mechatech.client.fx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.markin.mechatech.MechaTech;

import net.fabricmc.loader.api.FabricLoader;

/** Intensidade dos efeitos em % (0 desliga, 100 normal, até 200). Arquivo: config/mechatech-fx.json; no jogo: /mechafx. */
public final class FxConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("mechatech-fx.json");
	public static FxConfig INSTANCE = load();

	public int shake = 100, flash = 100, particles = 100;

	private static FxConfig load() {
		FxConfig c = null;
		if (Files.exists(FILE)) {
			try {
				c = GSON.fromJson(Files.readString(FILE), FxConfig.class);
			} catch (IOException | JsonParseException e) {
				MechaTech.LOGGER.warn("config/mechatech-fx.json inválido, usando o padrão", e);
			}
		}
		if (c == null) c = new FxConfig();
		c.clamp();
		if (!Files.exists(FILE)) c.save();
		return c;
	}

	private void clamp() {
		shake = Math.clamp(shake, 0, 200);
		flash = Math.clamp(flash, 0, 200);
		particles = Math.clamp(particles, 0, 200);
	}

	public void save() {
		clamp();
		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(this));
		} catch (IOException e) {
			MechaTech.LOGGER.warn("Não deu pra salvar config/mechatech-fx.json", e);
		}
	}
}
