package com.killsounds;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Config sederhana, disimpan di .minecraft/config/killsounds.json */
public final class KillSoundsConfig {
	public static final int MAX_VOLUME = 150;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static KillSoundsConfig instance = new KillSoundsConfig();

	/** Nama file (mis. "headshot.mp3") di folder killsounds. Kosong = mati. */
	public String selected = "";
	/** 0..150 (persen). */
	public int volume = 100;

	private KillSoundsConfig() {
	}

	public static KillSoundsConfig get() {
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("killsounds.json");
	}

	public static void load() {
		Path p = path();
		if (Files.exists(p)) {
			try (Reader r = Files.newBufferedReader(p)) {
				KillSoundsConfig loaded = GSON.fromJson(r, KillSoundsConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (Exception e) {
				KillSoundsClient.LOGGER.warn("Gagal membaca config, pakai default", e);
			}
		}
		if (instance.selected == null) {
			instance.selected = "";
		}
		instance.volume = Math.max(0, Math.min(MAX_VOLUME, instance.volume));
	}

	public static void save() {
		try {
			Files.createDirectories(path().getParent());
			try (Writer w = Files.newBufferedWriter(path())) {
				GSON.toJson(instance, w);
			}
		} catch (IOException e) {
			KillSoundsClient.LOGGER.warn("Gagal menyimpan config", e);
		}
	}
}
