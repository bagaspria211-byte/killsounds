package com.killsounds;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Decode .mp3 (JLayer) lalu mainkan lewat javax.sound.sampled.
 * Volume 0..150% dihitung langsung pada sample PCM (di atas 100% = penguatan, bisa clipping kalau file sudah keras).
 * Setiap play() menghentikan suara sebelumnya lalu mulai dari awal.
 */
public final class SoundEngine {
	private record Pcm(short[] samples, int channels, int sampleRate, long lastModified) {
	}

	private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "KillSounds-Audio");
		t.setDaemon(true);
		return t;
	});
	private static final Map<String, Pcm> CACHE = new ConcurrentHashMap<>();
	private static final AtomicInteger GENERATION = new AtomicInteger();
	private static final Object LOCK = new Object();
	private static Clip current;

	private SoundEngine() {
	}

	public static Path soundsDir() {
		return FabricLoader.getInstance().getGameDir().resolve("killsounds");
	}

	public static void ensureDir() {
		try {
			Files.createDirectories(soundsDir());
		} catch (Exception e) {
			KillSoundsClient.LOGGER.warn("Gagal membuat folder killsounds", e);
		}
	}

	/** Daftar nama file .mp3 di folder killsounds, urut abjad. */
	public static List<String> listSounds() {
		ensureDir();
		try (Stream<Path> s = Files.list(soundsDir())) {
			return s.filter(Files::isRegularFile)
					.map(p -> p.getFileName().toString())
					.filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".mp3"))
					.sorted(String.CASE_INSENSITIVE_ORDER)
					.toList();
		} catch (Exception e) {
			KillSoundsClient.LOGGER.warn("Gagal membaca folder killsounds", e);
			return List.of();
		}
	}

	/** Decode di background supaya play pertama tidak delay. */
	public static void preload(String fileName) {
		EXEC.execute(() -> {
			try {
				load(soundsDir().resolve(fileName));
			} catch (Exception e) {
				KillSoundsClient.LOGGER.warn("Gagal decode {}", fileName, e);
			}
		});
	}

	/** Mainkan dari awal; kalau sedang main, dihentikan dulu. Aman dipanggil dari thread game. */
	public static void play(String fileName, int volumePercent) {
		if (fileName == null || fileName.isEmpty() || volumePercent <= 0) {
			return;
		}
		final int gen = GENERATION.incrementAndGet();
		EXEC.execute(() -> playNow(fileName, volumePercent, gen));
	}

	private static void playNow(String fileName, int volumePercent, int gen) {
		stopCurrent();
		try {
			Pcm pcm = load(soundsDir().resolve(fileName));
			if (gen != GENERATION.get()) {
				return; // ada permintaan play yang lebih baru
			}
			byte[] data = scale(pcm.samples(), volumePercent / 100f);
			AudioFormat format = new AudioFormat(pcm.sampleRate(), 16, pcm.channels(), true, false);
			Clip clip = AudioSystem.getClip();
			clip.open(format, data, 0, data.length);
			clip.addLineListener(e -> {
				if (e.getType() == LineEvent.Type.STOP) {
					clip.close();
				}
			});
			synchronized (LOCK) {
				if (gen != GENERATION.get()) {
					clip.close();
					return;
				}
				current = clip;
				clip.start();
			}
		} catch (Exception e) {
			KillSoundsClient.LOGGER.warn("Gagal memutar {}", fileName, e);
		}
	}

	private static void stopCurrent() {
		synchronized (LOCK) {
			if (current != null) {
				current.stop();
				current.close();
				current = null;
			}
		}
	}

	private static byte[] scale(short[] samples, float gain) {
		byte[] out = new byte[samples.length * 2];
		for (int i = 0; i < samples.length; i++) {
			int v = Math.round(samples[i] * gain);
			if (v > Short.MAX_VALUE) {
				v = Short.MAX_VALUE;
			} else if (v < Short.MIN_VALUE) {
				v = Short.MIN_VALUE;
			}
			out[2 * i] = (byte) v;
			out[2 * i + 1] = (byte) (v >> 8);
		}
		return out;
	}

	private static Pcm load(Path file) throws Exception {
		String key = file.toString();
		long modified = Files.getLastModifiedTime(file).toMillis();
		Pcm cached = CACHE.get(key);
		if (cached != null && cached.lastModified() == modified) {
			return cached;
		}

		short[] all = new short[1 << 16];
		int size = 0;
		int channels = 2;
		int rate = 44100;

		try (InputStream in = new BufferedInputStream(Files.newInputStream(file))) {
			Bitstream bitstream = new Bitstream(in);
			Decoder decoder = new Decoder();
			try {
				Header header;
				while ((header = bitstream.readFrame()) != null) {
					SampleBuffer out = (SampleBuffer) decoder.decodeFrame(header, bitstream);
					channels = out.getChannelCount();
					rate = out.getSampleFrequency();
					int len = out.getBufferLength();
					if (size + len > all.length) {
						all = Arrays.copyOf(all, Math.max(all.length * 2, size + len));
					}
					System.arraycopy(out.getBuffer(), 0, all, size, len);
					size += len;
					bitstream.closeFrame();
				}
			} finally {
				bitstream.close();
			}
		}

		if (size == 0) {
			throw new IllegalStateException("File mp3 kosong / tidak bisa didecode: " + file.getFileName());
		}
		Pcm pcm = new Pcm(Arrays.copyOf(all, size), channels, rate, modified);
		CACHE.put(key, pcm);
		return pcm;
	}
}
