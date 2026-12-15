package com.killsounds;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Deteksi kill oleh pemain lokal (client-side, jalan di singleplayer maupun server):
 * 1. Saat pemain memukul makhluk hidup, id entity dicatat beserta game time.
 * 2. Tiap tick dicek: kalau entity itu mati (health <= 0) dalam jendela waktu setelah pukulan terakhir -> kill.
 * Kill oleh pemain lain tidak pernah dicatat, jadi tidak ada suara.
 */
public final class KillTracker {
	/** Berapa lama (tick) setelah pukulan terakhir kematian masih dihitung sebagai kill kita. 100 tick = 5 detik. */
	private static final long WINDOW_TICKS = 100;

	private static final Map<Integer, Long> TARGETS = new HashMap<>();

	private KillTracker() {
	}

	public static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (level.isClientSide()
					&& player == Minecraft.getInstance().player
					&& entity instanceof LivingEntity living
					&& !(entity instanceof ArmorStand)
					&& living.getHealth() > 0) {
				TARGETS.put(entity.getId(), level.getGameTime());
			}
			return InteractionResult.PASS;
		});

		ClientTickEvents.END_CLIENT_TICK.register(KillTracker::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			TARGETS.clear();
			return;
		}
		if (TARGETS.isEmpty()) {
			return;
		}

		long now = mc.level.getGameTime();
		boolean kill = false;

		Iterator<Map.Entry<Integer, Long>> it = TARGETS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Long> entry = it.next();
			Entity entity = mc.level.getEntity(entry.getKey());
			if (entity == null || now - entry.getValue() > WINDOW_TICKS) {
				it.remove();
				continue;
			}
			if (entity instanceof LivingEntity living && (living.isDeadOrDying() || living.getHealth() <= 0)) {
				it.remove();
				kill = true;
			}
		}

		if (kill) {
			KillSoundsConfig cfg = KillSoundsConfig.get();
			SoundEngine.play(cfg.selected, cfg.volume); // main ulang dari awal kalau masih berbunyi
		}
	}
}
