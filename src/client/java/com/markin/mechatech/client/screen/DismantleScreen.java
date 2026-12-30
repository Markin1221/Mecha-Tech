package com.markin.mechatech.client.screen;

import com.markin.mechatech.menu.DismantleMenu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** Tela do puzzle: os parafusos piscam em ordem e o jogador repete. */
public class DismantleScreen extends AbstractContainerScreen<DismantleMenu> {
	private static final int W = 176, H = 190, GRID_X = 43, GRID_Y = 58, CELL = 30, FLASH = 12;
	private static final int CYAN = 0xFF7DF9E8, GRAY = 0xFF8FA3B8, RED = 0xFFFF6060, GREEN = 0xFF70F090, ORANGE = 0xFFFFB050;
	private static final String[] KEYS = {"head", "torso", "arm_left", "arm_right", "legs", "backpack"};

	private int seed = -1, clock, pressed = -1, pressTime;

	public DismantleScreen(DismantleMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, W, H);
		this.titleLabelX = 10;
		this.titleLabelY = 7;
		this.inventoryLabelY = 10000;
	}

	private int[] sequence() {
		return DismantleMenu.sequence(menu.data.get(DismantleMenu.SEED), menu.data.get(DismantleMenu.LENGTH));
	}

	/** Mostrando a ordem (o clique fica travado até acabar). */
	private boolean showing() {
		return clock < 15 + menu.data.get(DismantleMenu.LENGTH) * FLASH;
	}

	private int flashing() {
		int i = (clock - 15) / FLASH;
		return clock >= 15 && showing() && (clock - 15) % FLASH < FLASH - 4 ? sequence()[i] : -1;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (menu.data.get(DismantleMenu.SEED) != seed) {
			seed = menu.data.get(DismantleMenu.SEED);
			clock = 0;
		}
		clock++;
		if (pressTime > 0) pressTime--;
		if (flashing() >= 0 && (clock - 15) % FLASH == 0) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 0.8f + flashing() * 0.1f));
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int x = Mth.floor((event.x() - leftPos - GRID_X) / CELL), y = Mth.floor((event.y() - topPos - GRID_Y) / CELL);
		if (x >= 0 && x < 3 && y >= 0 && y < 3) {
			if (!showing() && menu.data.get(DismantleMenu.PART) >= 0) {
				pressed = y * 3 + x;
				pressTime = 5;
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pressed);
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		int x = leftPos, y = topPos;
		g.fill(x, y, x + W, y + H, 0xFF1B2028);
		g.fill(x + 2, y + 2, x + W - 2, y + H - 2, 0xFF59627A);
		g.fill(x + 4, y + 4, x + W - 4, y + H - 4, 0xFF2B313D);
		g.fill(x + 6, y + 5, x + W - 6, y + 18, 0xFF0A1418);
		// chapa com listras de perigo em volta dos parafusos
		int px = x + GRID_X - 8, py = y + GRID_Y - 8, ps = CELL * 3 + 16;
		for (int i = 0; i < ps; i += 6) {
			int c = i / 6 % 2 == 0 ? 0xFFE8AC2C : 0xFF222226;
			g.fill(px + i, py, Math.min(px + i + 6, px + ps), py + 3, c);
			g.fill(px + i, py + ps - 3, Math.min(px + i + 6, px + ps), py + ps, c);
		}
		g.fillGradient(px, py + 3, px + ps, py + ps - 3, 0xFFA9B2C6, 0xFF737C92);
		int flash = flashing(), step = menu.data.get(DismantleMenu.STEP);
		int[] seq = sequence();
		for (int i = 0; i < 9; i++) {
			int cx = x + GRID_X + i % 3 * CELL + CELL / 2, cy = y + GRID_Y + i / 3 * CELL + CELL / 2;
			boolean hover = !showing() && Math.abs(mouseX - cx) < CELL / 2 && Math.abs(mouseY - cy) < CELL / 2;
			boolean lit = i == flash || i == pressed && pressTime > 0;
			bolt(g, cx, cy, lit ? CYAN : hover ? 0xFFDDE4F0 : 0xFF8C95AA, lit);
		}
		// progresso da sequência
		for (int i = 0; i < seq.length; i++) {
			int bx = x + W / 2 - seq.length * 6 + i * 12;
			g.fill(bx, y + H - 26, bx + 10, y + H - 21, i < step ? GREEN : 0xFF141A20);
		}
	}

	private static void bolt(GuiGraphicsExtractor g, int cx, int cy, int color, boolean lit) {
		if (lit) g.fill(cx - 12, cy - 12, cx + 12, cy + 12, 0x507DF9E8);
		g.fill(cx - 9, cy - 5, cx + 9, cy + 7, 0xFF3A4152);
		g.fill(cx - 5, cy - 9, cx + 5, cy + 11, 0xFF3A4152);
		g.fill(cx - 9, cy - 6, cx + 9, cy + 5, color);
		g.fill(cx - 6, cy - 9, cx + 6, cy + 8, color);
		g.fill(cx - 5, cy - 8, cx + 5, cy - 7, 0x60FFFFFF);
		g.fill(cx - 5, cy - 1, cx + 5, cy + 1, 0xFF20252F);
		g.fill(cx - 1, cy - 5, cx + 1, cy + 5, 0xFF20252F);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, titleLabelX, titleLabelY, CYAN, true);
		int part = menu.data.get(DismantleMenu.PART);
		if (part < 0) return;
		g.text(font, Component.translatable("gui.mechatech.removing", Component.translatable("gui.mechatech.slot." + KEYS[part])), 10, 23, 0xFFE8EEF5, false);
		g.text(font, Component.translatable(showing() ? "gui.mechatech.watch" : "gui.mechatech.repeat"), 10, 35, showing() ? ORANGE : GREEN, false);
		int r = menu.data.get(DismantleMenu.RESULT);
		if (r > 0 && clock < 60) {
			Component c = Component.translatable("gui.mechatech.dismantle_result." + r);
			g.text(font, c, (W - font.width(c)) / 2, H - 16, r == 1 ? GREEN : RED, false);
		}
	}
}
