package com.killsounds.client;

import com.killsounds.KillSoundsConfig;
import com.killsounds.SoundEngine;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** GUI ala Minecraft biasa: daftar sound (paging), slider volume 0-150, tombol tes, off, refresh. */
public class KillSoundsScreen extends Screen {
	private static final int ROWS = 5;
	private static final int WIDTH = 200;
	private static final int TOTAL_HEIGHT = 232;

	private final Screen parent;
	private List<String> files = List.of();
	private int page = 0;
	private int top;

	public KillSoundsScreen(Screen parent) {
		super(Component.translatable("killsounds.screen.title"));
		this.parent = parent;
	}

	private int pageCount() {
		return Math.max(1, (files.size() + ROWS - 1) / ROWS);
	}

	@Override
	protected void init() {
		KillSoundsConfig cfg = KillSoundsConfig.get();
		files = SoundEngine.listSounds();
		page = Math.max(0, Math.min(page, pageCount() - 1));

		int cx = this.width / 2;
		int left = cx - WIDTH / 2;
		top = Math.max(6, (this.height - TOTAL_HEIGHT) / 2);

		// Daftar sound
		int rowsY = top + 24;
		for (int i = 0; i < ROWS; i++) {
			int index = page * ROWS + i;
			if (index >= files.size()) {
				break;
			}
			String name = files.get(index);
			boolean selected = name.equals(cfg.selected);
			Component label = Component.literal(name)
					.withStyle(selected ? ChatFormatting.GREEN : ChatFormatting.WHITE);
			this.addRenderableWidget(Button.builder(label, b -> {
				cfg.selected = name;
				KillSoundsConfig.save();
				SoundEngine.preload(name);
				this.rebuildWidgets();
			}).bounds(left, rowsY + i * 22, WIDTH, 20).build());
		}

		// Paging
		int pageY = top + 138;
		Button prev = Button.builder(Component.literal("<"), b -> {
			page--;
			this.rebuildWidgets();
		}).bounds(left, pageY, 30, 20).build();
		prev.active = page > 0;
		this.addRenderableWidget(prev);

		Button next = Button.builder(Component.literal(">"), b -> {
			page++;
			this.rebuildWidgets();
		}).bounds(left + WIDTH - 30, pageY, 30, 20).build();
		next.active = page < pageCount() - 1;
		this.addRenderableWidget(next);

		// Volume
		this.addRenderableWidget(new VolumeSlider(left, top + 164, WIDTH, 20));

		// Test / Off / Refresh
		int btnY = top + 188;
		this.addRenderableWidget(Button.builder(Component.translatable("killsounds.screen.test"), b -> {
			if (!cfg.selected.isEmpty()) {
				SoundEngine.play(cfg.selected, cfg.volume);
			}
		}).bounds(left, btnY, 64, 20).build());

		this.addRenderableWidget(Button.builder(Component.translatable("killsounds.screen.off"), b -> {
			cfg.selected = "";
			KillSoundsConfig.save();
			this.rebuildWidgets();
		}).bounds(left + 68, btnY, 64, 20).build());

		this.addRenderableWidget(Button.builder(Component.translatable("killsounds.screen.refresh"), b ->
				this.rebuildWidgets()
		).bounds(left + 136, btnY, 64, 20).build());

		// Selesai
		this.addRenderableWidget(Button.builder(Component.translatable("killsounds.screen.done"), b ->
				this.onClose()
		).bounds(left, top + 212, WIDTH, 20).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);

		int cx = this.width / 2;
		graphics.drawCenteredString(this.font, this.title, cx, top, 0xFFFFFFFF);
		graphics.drawCenteredString(this.font, Component.translatable("killsounds.screen.hint"), cx, top + 11, 0xFFAAAAAA);

		if (files.isEmpty()) {
			graphics.drawCenteredString(this.font, Component.translatable("killsounds.screen.empty"),
					cx, top + 24 + 55, 0xFFFF5555);
		}
		graphics.drawCenteredString(this.font,
				Component.translatable("killsounds.screen.page", page + 1, pageCount()),
				cx, top + 138 + 6, 0xFFFFFFFF);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (pageCount() > 1 && scrollY != 0) {
			int newPage = Math.max(0, Math.min(pageCount() - 1, page + (scrollY < 0 ? 1 : -1)));
			if (newPage != page) {
				page = newPage;
				this.rebuildWidgets();
			}
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(parent);
	}

	@Override
	public void removed() {
		KillSoundsConfig.save();
	}

	/** Slider 0..150 (persen). */
	private static class VolumeSlider extends AbstractSliderButton {
		VolumeSlider(int x, int y, int width, int height) {
			super(x, y, width, height, Component.empty(),
					KillSoundsConfig.get().volume / (double) KillSoundsConfig.MAX_VOLUME);
			this.updateMessage();
		}

		private int percent() {
			return (int) Math.round(this.value * KillSoundsConfig.MAX_VOLUME);
		}

		@Override
		protected void updateMessage() {
			this.setMessage(Component.translatable("killsounds.screen.volume", percent()));
		}

		@Override
		protected void applyValue() {
			KillSoundsConfig.get().volume = percent();
		}
	}
}
